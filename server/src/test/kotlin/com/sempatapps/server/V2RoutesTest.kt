package com.sempatapps.server

import com.sempatapps.server.ai.CekPangan
import com.sempatapps.server.auth.AuthService
import com.sempatapps.server.auth.CekOtpRequest
import com.sempatapps.server.auth.CekOtpResponse
import com.sempatapps.server.auth.DaftarRequest
import com.sempatapps.server.auth.KirimOtpRequest
import com.sempatapps.server.auth.KirimOtpResponse
import com.sempatapps.server.auth.LokasiDto
import com.sempatapps.server.auth.MasukRequest
import com.sempatapps.server.auth.SesiResponse
import com.sempatapps.server.auth.TokenService
import com.sempatapps.server.chat.IsiPercakapanDto
import com.sempatapps.server.chat.KirimPesanRequest
import com.sempatapps.server.chat.PercakapanDto
import com.sempatapps.server.contoh.DataContoh
import com.sempatapps.server.db.Donasi
import com.sempatapps.server.db.SEMUA_TABEL
import com.sempatapps.server.db.Users
import com.sempatapps.server.donasi.AjukanRequest
import com.sempatapps.server.donasi.BuatDonasiRequest
import com.sempatapps.server.donasi.DonasiDto
import com.sempatapps.server.donasi.PengajuanDto
import com.sempatapps.server.foto.FotoService
import com.sempatapps.server.notifikasi.NotifikasiDto
import com.sempatapps.server.profil.ProfilDto
import com.sempatapps.server.push.IsiPush
import com.sempatapps.server.push.PerangkatRequest
import com.sempatapps.server.push.Push
import com.sempatapps.server.sekitar.KebutuhanDto
import com.sempatapps.server.sekitar.OrangSekitarDto
import com.sempatapps.server.sekitar.titikSamar
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.io.File
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Chat, peta sekitar, push, daftar tanpa KTP, dan data contoh. */
class V2RoutesTest {

    private lateinit var db: Database

    private fun ApplicationTestBuilder.siapkan(): HttpClient {
        db = Database.connect("jdbc:h2:mem:${UUID.randomUUID()};MODE=MySQL;DB_CLOSE_DELAY=-1", "org.h2.Driver")
        transaction(db) { SchemaUtils.create(*SEMUA_TABEL) }
        val tokens = TokenService("rahasia-test")
        val auth = AuthService(db, tokens, nikSecret = "nik-test", otpDevMode = true)
        application { module(Layanan.buat(db, tokens, auth)) }
        return createClient { install(ContentNegotiation) { json() } }
    }

    @AfterTest
    fun bersihkan() {
        Push.pengirim = null
    }

    private suspend fun HttpClient.kirim(path: String, body: Any? = null, token: String? = null) = post(path) {
        token?.let { bearerAuth(it) }
        contentType(ContentType.Application.Json)
        setBody(body ?: emptyMap<String, String>())
    }

    private suspend fun HttpClient.taruh(path: String, body: Any, token: String) = put(path) {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun HttpClient.ambil(path: String, token: String) = get(path) { bearerAuth(token) }

    /** Daftar tanpa KTP: NIK dan tanggal lahir kosong. */
    private suspend fun HttpClient.daftar(noHp: String, nama: String, peran: String, lat: Double = 3.5668, lng: Double = 98.6561): SesiResponse {
        val kode = assertNotNull(kirim("/auth/otp/kirim", KirimOtpRequest(noHp)).body<KirimOtpResponse>().kodeDev)
        val verif = kirim("/auth/otp/cek", CekOtpRequest(noHp, kode)).body<CekOtpResponse>().tokenVerifikasi
        val req = DaftarRequest(
            tokenVerifikasi = verif, peran = peran, nama = nama, kabupatenKota = "Kota Medan",
            lokasi = LokasiDto(lat, lng, "Jl. Dr. Mansyur No. 9, Padang Bulan, Medan Baru", "pagar hijau"), password = "rahasia123",
        )
        return kirim("/auth/daftar", req).body()
    }

    private fun nasi() = BuatDonasiRequest(
        nama = "Nasi kotak", kategori = "Makanan Siap Saji", jumlah = "5 kotak", beratGram = 2000,
        batasAmbil = Instant.now().plus(Duration.ofHours(5)).toString(),
    )

    @Test
    fun `daftar tanpa KTP boleh, lebih dari satu orang`() = testApplication {
        val client = siapkan()
        val a = client.daftar("081111111111", "Ratna", "DONOR")
        val b = client.daftar("082222222222", "Siti", "RECIPIENT")

        val profil = client.ambil("/me", a.token).body<ProfilDto>()
        assertEquals("", profil.nik)
        assertEquals("", profil.tanggalLahir)
        assertEquals("Siti", b.user.nama)
    }

    @Test
    fun `kode masuk tidak pernah ikut di balasan server`() = testApplication {
        val client = siapkan()
        client.daftar("081111111111", "Ratna", "DONOR")

        val balasan = client.kirim("/auth/masuk/otp/kirim", KirimOtpRequest("081111111111"))

        assertEquals(HttpStatusCode.OK, balasan.status)
        assertNull(balasan.body<KirimOtpResponse>().kodeDev)
    }

    @Test
    fun `alamat tepat dan chat baru terbuka setelah disetujui`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR").token
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT", lat = 3.5700).token
        val lain = client.daftar("083333333333", "Joko", "RECIPIENT").token
        val donasi = client.kirim("/donasi", nasi(), donatur).body<DonasiDto>()
        assertTrue(donasi.lokasiTepat)

        val sebelum = client.ambil("/donasi/${donasi.id}", penerima).body<DonasiDto>()
        assertFalse(sebelum.lokasiTepat)
        assertEquals("Padang Bulan, Medan Baru", sebelum.alamatAmbil)
        assertTrue(sebelum.latitude != 3.5668)
        assertEquals("", sebelum.patokan)

        val aju = client.kirim("/donasi/${donasi.id}/pengajuan", AjukanRequest("untuk anak"), penerima).body<PengajuanDto>()
        assertEquals(1, client.ambil("/donasi/saya", donatur).body<List<DonasiDto>>().single().permintaanMenunggu)
        assertEquals(HttpStatusCode.Conflict, client.ambil("/chat/${aju.id}", penerima).status)

        client.kirim("/pengajuan/${aju.id}/setujui", token = donatur)
        val sesudah = client.ambil("/pengajuan/${aju.id}", penerima).body<PengajuanDto>()
        assertEquals("Jl. Dr. Mansyur No. 9, Padang Bulan, Medan Baru", sesudah.donasi?.alamatAmbil)
        assertEquals("pagar hijau", sesudah.donasi?.patokan)
        assertEquals(3.5668, sesudah.donasi?.latitude)

        // Chat dua arah, tanda dibaca, dan orang luar tidak bisa mengintip.
        assertEquals(HttpStatusCode.Created, client.kirim("/chat/${aju.id}", KirimPesanRequest("Saya berangkat ya"), penerima).status)
        assertEquals(1, client.ambil("/chat", donatur).body<List<PercakapanDto>>().single().belumDibaca)
        val isi = client.ambil("/chat/${aju.id}", donatur).body<IsiPercakapanDto>()
        assertEquals("Siti", isi.percakapan.namaLawan)
        assertFalse(isi.pesan.single().dariSaya)
        assertEquals(0, client.ambil("/chat", donatur).body<List<PercakapanDto>>().single().belumDibaca)
        assertTrue(client.ambil("/chat/${aju.id}", penerima).body<IsiPercakapanDto>().pesan.single().dibaca)
        assertEquals(HttpStatusCode.NotFound, client.ambil("/chat/${aju.id}", lain).status)
        assertEquals(HttpStatusCode.NotFound, client.ambil("/pengajuan/${aju.id}", lain).status)
        assertEquals(HttpStatusCode.BadRequest, client.kirim("/chat/${aju.id}", KirimPesanRequest("   "), penerima).status)
    }

    @Test
    fun `peta sekitar hanya berisi yang sedang butuh atau sedang berbagi`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT", lat = 3.5740)

        // Belum ada yang butuh dan belum ada pangan: peta kosong.
        assertTrue(client.ambil("/sekitar", donatur.token).body<List<OrangSekitarDto>>().isEmpty())
        assertTrue(client.ambil("/sekitar", penerima.token).body<List<OrangSekitarDto>>().isEmpty())

        client.taruh("/me/kebutuhan", KebutuhanDto("Makanan Siap Saji", 4, "makan malam"), penerima.token)
        client.kirim("/donasi", nasi().copy(radiusKm = 3), donatur.token)

        val butuh = client.ambil("/sekitar?radiusKm=3", donatur.token).body<List<OrangSekitarDto>>().single()
        assertEquals("Siti", butuh.nama)
        assertEquals("Makanan Siap Saji untuk 4 orang", butuh.ringkas)
        assertEquals(titikSamar(UUID.fromString(penerima.user.id), 3.5740, 98.6561), butuh.latitude to butuh.longitude)
        assertEquals("1 pangan tersedia", client.ambil("/sekitar", penerima.token).body<List<OrangSekitarDto>>().single().ringkas)

        // Di luar radius yang dipilih donatur: tidak ditawarkan.
        assertTrue(client.ambil("/sekitar?lat=3.65&lng=98.65&radiusKm=25", penerima.token).body<List<OrangSekitarDto>>().isEmpty())
        // Penerima mematikan kebutuhannya: hilang dari peta donatur.
        client.taruh("/me/kebutuhan", KebutuhanDto("Makanan Siap Saji", 4, aktif = false), penerima.token)
        assertTrue(client.ambil("/sekitar", donatur.token).body<List<OrangSekitarDto>>().isEmpty())
    }

    @Test
    fun `push dikirim setelah tersimpan, lengkap dengan layar tujuannya`() = testApplication {
        val terkirim = mutableListOf<Pair<UUID, IsiPush>>()
        Push.pengirim = com.sempatapps.server.push.PengirimPush { id, isi -> terkirim += id to isi }
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "SITI RAHMA", "RECIPIENT", lat = 3.5700)
        client.taruh("/me/kebutuhan", KebutuhanDto("Makanan Siap Saji", 4), penerima.token)

        val donasi = client.kirim("/donasi", nasi(), donatur.token).body<DonasiDto>()
        assertEquals(penerima.user.id to "donasi:${donasi.id}", terkirim.single().let { it.first.toString() to it.second.tujuan })

        val aju = client.kirim("/donasi/${donasi.id}/pengajuan", AjukanRequest(), penerima.token).body<PengajuanDto>()
        assertEquals("Siti Rahma meminta Nasi kotak. Lihat dan jawab, ya.", terkirim.last().second.pesan)
        // Permintaan yang gagal (dobel) tidak mengirim apa-apa.
        client.kirim("/donasi/${donasi.id}/pengajuan", AjukanRequest(), penerima.token)
        assertEquals(2, terkirim.size)

        client.kirim("/pengajuan/${aju.id}/setujui", token = donatur.token)
        client.kirim("/chat/${aju.id}", KirimPesanRequest("Sudah siap"), donatur.token)
        assertEquals(IsiPush("Ratna", "Sudah siap", "chat:${aju.id}"), terkirim.last().second)
        // Chat tidak menumpuk di daftar notifikasi.
        assertEquals(2, client.ambil("/notifikasi", penerima.token).body<List<NotifikasiDto>>().size)
    }

    @Test
    fun `token HP pindah ke akun yang terakhir masuk`() = testApplication {
        val client = siapkan()
        val a = client.daftar("081111111111", "Ratna", "DONOR").token
        val b = client.daftar("082222222222", "Siti", "RECIPIENT").token

        assertEquals(HttpStatusCode.NoContent, client.taruh("/me/perangkat", PerangkatRequest("tokenhp"), a).status)
        assertEquals(HttpStatusCode.NoContent, client.taruh("/me/perangkat", PerangkatRequest("tokenhp"), b).status)
        // A keluar: token sudah milik B, jadi tidak ikut terhapus.
        client.delete("/me/perangkat") { bearerAuth(a); contentType(ContentType.Application.Json); setBody(PerangkatRequest("tokenhp")) }

        val sisa = transaction(db) { com.sempatapps.server.db.Perangkat.selectAll().count() }
        assertEquals(1, sisa)
    }

    @Test
    fun `cek AI tanpa kunci menjawab tidak tersedia, bukan error`() = testApplication {
        val client = siapkan()
        val token = client.daftar("081111111111", "Ratna", "DONOR").token
        val jpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2)

        val balasan = client.post("/ai/cek-pangan?nama=Nasi") { bearerAuth(token); setBody(jpg) }

        assertEquals(HttpStatusCode.ServiceUnavailable, balasan.status)
    }

    @Test
    fun `jawaban AI di luar pilihan dibuang`() {
        val cek = CekPangan("kunci")
        fun jawaban(isi: String) = """{"candidates":[{"content":{"parts":[{"text":${kotlinx.serialization.json.JsonPrimitive(isi)}}]}}]}"""

        assertEquals("CEK_LAGI", cek.bacaJawaban(jawaban("""{"hasil":"CEK_LAGI","alasan":"buram","saran":"cium baunya"}"""))?.hasil)
        assertNull(cek.bacaJawaban(jawaban("""{"hasil":"AMAN","alasan":"a","saran":"b"}""")))
        assertNull(cek.bacaJawaban("bukan json"))
    }

    @Test
    fun `data contoh terisi sekali, terlihat di peta, dan batas ambilnya disegarkan`() = testApplication {
        val client = siapkan()
        val folder = File(System.getProperty("java.io.tmpdir"), "sempat-contoh-${UUID.randomUUID()}")
        val contoh = DataContoh(db, FotoService(folder), "contoh-rahasia")

        assertTrue(contoh.isi())
        assertFalse(contoh.isi())
        assertEquals(14, transaction(db) { Users.selectAll().count() })

        val penerima = client.daftar("082222222222", "Andi", "RECIPIENT").token
        val donatur = client.daftar("081111111111", "Budi", "DONOR").token
        val berbagi = client.ambil("/sekitar?radiusKm=10", penerima).body<List<OrangSekitarDto>>()
        val butuh = client.ambil("/sekitar?radiusKm=10", donatur).body<List<OrangSekitarDto>>()
        assertTrue(berbagi.size >= 5 && berbagi.all { it.fotoUrl != null })
        assertEquals(6, butuh.size)

        // Semua pangan kedaluwarsa, lalu disegarkan.
        val jumlah = client.ambil("/donasi", penerima).body<List<DonasiDto>>().size
        transaction(db) { Donasi.update { it[batasAmbil] = Instant.now() - Duration.ofHours(1) } }
        assertTrue(client.ambil("/donasi", penerima).body<List<DonasiDto>>().isEmpty())
        contoh.segarkan()
        assertEquals(jumlah, client.ambil("/donasi", penerima).body<List<DonasiDto>>().size)

        // Masuk hanya dengan password, tidak pernah lewat WhatsApp.
        assertEquals(HttpStatusCode.OK, client.kirim("/auth/masuk", MasukRequest("080000000001", "contoh-rahasia")).status)
        assertEquals(HttpStatusCode.Forbidden, client.kirim("/auth/masuk/otp/kirim", KirimOtpRequest("080000000001")).status)
        folder.deleteRecursively()
    }
}
