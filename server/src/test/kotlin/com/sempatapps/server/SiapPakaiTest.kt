package com.sempatapps.server

import com.sempatapps.server.auth.AuthService
import com.sempatapps.server.auth.CekOtpRequest
import com.sempatapps.server.auth.CekOtpResponse
import com.sempatapps.server.auth.DaftarRequest
import com.sempatapps.server.auth.GantiPasswordRequest
import com.sempatapps.server.auth.HapusAkunRequest
import com.sempatapps.server.auth.KirimOtpRequest
import com.sempatapps.server.auth.KirimOtpResponse
import com.sempatapps.server.auth.LokasiDto
import com.sempatapps.server.auth.MasukRequest
import com.sempatapps.server.auth.SesiResponse
import com.sempatapps.server.auth.TokenService
import com.sempatapps.server.auth.UbahNamaRequest
import com.sempatapps.server.db.Donasi
import com.sempatapps.server.db.SEMUA_TABEL
import com.sempatapps.server.donasi.AjukanRequest
import com.sempatapps.server.donasi.BuatDonasiRequest
import com.sempatapps.server.donasi.DonasiDto
import com.sempatapps.server.donasi.PengajuanDto
import com.sempatapps.server.donasi.PenjagaWaktu
import com.sempatapps.server.donasi.UbahWaktuRequest
import com.sempatapps.server.keamanan.LaporRequest
import com.sempatapps.server.keamanan.LaporanAdmin
import com.sempatapps.server.keamanan.MasukAdminRequest
import com.sempatapps.server.keamanan.TokenAdmin
import com.sempatapps.server.notifikasi.NotifikasiDto
import com.sempatapps.server.profil.ProfilDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Hal-hal yang baru terasa waktu dipakai sungguhan: lupa, telat, tidak datang, iseng, dan pengelola. */
class SiapPakaiTest {

    private lateinit var db: Database

    private fun ApplicationTestBuilder.siapkan(adminPassword: String? = SANDI_ADMIN): HttpClient {
        db = Database.connect("jdbc:h2:mem:${UUID.randomUUID()};MODE=MySQL;DB_CLOSE_DELAY=-1", "org.h2.Driver")
        transaction(db) { SchemaUtils.create(*SEMUA_TABEL) }
        val tokens = TokenService("rahasia-test")
        val auth = AuthService(db, tokens, nikSecret = "nik-test", otpDevMode = true)
        application { module(Layanan.buat(db, tokens, auth, adminPassword = adminPassword)) }
        return createClient { install(ContentNegotiation) { json() } }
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

    private suspend fun HttpClient.daftar(noHp: String, nama: String, peran: String): String {
        val kode = assertNotNull(kirim("/auth/otp/kirim", KirimOtpRequest(noHp)).body<KirimOtpResponse>().kodeDev)
        val verif = kirim("/auth/otp/cek", CekOtpRequest(noHp, kode)).body<CekOtpResponse>().tokenVerifikasi
        val req = DaftarRequest(
            tokenVerifikasi = verif, peran = peran, nama = nama, kabupatenKota = "Kota Medan",
            lokasi = LokasiDto(3.5668, 98.6561, "Jl. Dr. Mansyur No. 9, Padang Bulan, Medan Baru", "pagar hijau"), password = "rahasia123",
        )
        return kirim("/auth/daftar", req).body<SesiResponse>().token
    }

    private suspend fun HttpClient.bagikan(token: String, lokasi: LokasiDto? = null): DonasiDto = kirim(
        "/donasi",
        BuatDonasiRequest(
            nama = "Nasi kotak", kategori = "Makanan Siap Saji", jumlah = "5 kotak", beratGram = 2000,
            batasAmbil = Instant.now().plus(Duration.ofHours(5)).toString(), lokasi = lokasi,
        ),
        token,
    ).body()

    private suspend fun HttpClient.minta(token: String, donasiId: String): PengajuanDto =
        kirim("/donasi/$donasiId/pengajuan", AjukanRequest("Untuk keluarga"), token).body()

    private suspend fun HttpClient.judulNotifikasi(token: String) =
        ambil("/notifikasi", token).body<List<NotifikasiDto>>().map { it.judul }

    /** Seolah-olah waktu ambilnya [selisih] dari sekarang. */
    private fun geserBatas(donasiId: String, selisih: Duration) = transaction(db) {
        Donasi.update({ Donasi.id eq UUID.fromString(donasiId) }) { it[batasAmbil] = Instant.now() + selisih }
    }

    private suspend fun HttpClient.admin(): String =
        kirim("/admin/api/masuk", MasukAdminRequest(SANDI_ADMIN)).body<TokenAdmin>().token

    @Test
    fun `patokan yang ditulis di donasi sampai ke penerima yang disetujui`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT")
        val d = client.bagikan(donatur, LokasiDto(3.57, 98.66, "Jl. Pembangunan, Medan Baru", "sebelah masjid"))
        val aju = client.minta(penerima, d.id)
        client.kirim("/pengajuan/${aju.id}/setujui", token = donatur)

        assertEquals("sebelah masjid", client.ambil("/donasi/${d.id}", penerima).body<DonasiDto>().patokan)
    }

    @Test
    fun `waktu habis menutup donasi dan permintaannya, lalu bisa diperpanjang`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT")
        val d = client.bagikan(donatur)
        val aju = client.minta(penerima, d.id)
        geserBatas(d.id, Duration.ofMinutes(-1))

        assertEquals(HttpStatusCode.Conflict, client.kirim("/pengajuan/${aju.id}/setujui", token = donatur).status)
        PenjagaWaktu(db).periksa()

        assertEquals("HABIS", client.ambil("/donasi/${d.id}", donatur).body<DonasiDto>().status)
        assertEquals("HABIS", client.ambil("/pengajuan/${aju.id}", penerima).body<PengajuanDto>().status)
        assertContains(client.judulNotifikasi(penerima), "Waktu ambilnya sudah habis")
        assertContains(client.judulNotifikasi(donatur), "Waktu ambil sudah habis")

        val baru = UbahWaktuRequest(Instant.now().plus(Duration.ofHours(3)).toString())
        assertEquals("TERSEDIA", client.taruh("/donasi/${d.id}/waktu", baru, donatur).body<DonasiDto>().status)
        assertEquals(1, client.ambil("/donasi", penerima).body<List<DonasiDto>>().size)
        assertEquals(HttpStatusCode.Forbidden, client.taruh("/donasi/${d.id}/waktu", baru, penerima).status)
    }

    @Test
    fun `pengingat dikirim sekali saja`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT")
        val d = client.bagikan(donatur)
        val aju = client.minta(penerima, d.id)
        client.kirim("/pengajuan/${aju.id}/setujui", token = donatur)
        transaction(db) {
            com.sempatapps.server.db.Pengajuan.update { it[diperbaruiPada] = Instant.now() - Duration.ofHours(1) }
        }

        geserBatas(d.id, Duration.ofMinutes(40))
        repeat(2) { PenjagaWaktu(db).periksa() }
        assertEquals(1, client.judulNotifikasi(penerima).count { it == "Jangan lupa ambil panganmu" })

        geserBatas(d.id, Duration.ofHours(-2))
        repeat(2) { PenjagaWaktu(db).periksa() }
        assertEquals(1, client.judulNotifikasi(donatur).count { it == "Pangannya sudah diambil?" })
        assertEquals("DIPROSES", client.ambil("/donasi/${d.id}", donatur).body<DonasiDto>().status)
    }

    @Test
    fun `donatur bisa menandai sudah diambil atau tidak datang`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT")

        val a = client.bagikan(donatur)
        val ajuA = client.minta(penerima, a.id)
        assertEquals(HttpStatusCode.Conflict, client.kirim("/pengajuan/${ajuA.id}/diserahkan", token = donatur).status)
        client.kirim("/pengajuan/${ajuA.id}/setujui", token = donatur)
        assertEquals(HttpStatusCode.Forbidden, client.kirim("/pengajuan/${ajuA.id}/diserahkan", token = penerima).status)
        assertEquals("DITERIMA", client.kirim("/pengajuan/${ajuA.id}/diserahkan", token = donatur).body<PengajuanDto>().status)
        assertEquals("SELESAI", client.ambil("/donasi/${a.id}", donatur).body<DonasiDto>().status)

        val b = client.bagikan(donatur)
        val ajuB = client.minta(penerima, b.id)
        client.kirim("/pengajuan/${ajuB.id}/setujui", token = donatur)
        val hasil = client.kirim("/pengajuan/${ajuB.id}/tidak-datang", token = donatur).body<PengajuanDto>()
        assertEquals("TIDAK_DATANG", hasil.status)
        assertNull(hasil.noHpKontak)
        assertEquals("TERSEDIA", client.ambil("/donasi/${b.id}", donatur).body<DonasiDto>().status)
    }

    @Test
    fun `satu orang paling banyak punya lima permintaan berjalan`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT")
        repeat(5) { client.minta(penerima, client.bagikan(donatur).id) }

        val keenam = client.kirim("/donasi/${client.bagikan(donatur).id}/pengajuan", AjukanRequest(), penerima)
        assertEquals(HttpStatusCode.Conflict, keenam.status)
        assertContains(keenam.bodyAsText(), "5 permintaan berjalan")
    }

    @Test
    fun `pangan disembunyikan setelah dilaporkan lebih dari lima orang, lalu pengelola bisa memulihkan`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val pelapor = (1..7).map { client.daftar("08222222222$it", "Penerima $it", "RECIPIENT") }
        val d = client.bagikan(donatur)
        val lapor = LaporRequest("Pangan tidak layak", "Baunya aneh")
        suspend fun tampil() = client.ambil("/donasi", pelapor[6]).body<List<DonasiDto>>().size

        assertEquals(HttpStatusCode.BadRequest, client.kirim("/donasi/${d.id}/lapor", lapor, donatur).status)
        pelapor.take(5).forEach { assertEquals(HttpStatusCode.NoContent, client.kirim("/donasi/${d.id}/lapor", lapor, it).status) }
        // Orang yang sama tidak dihitung dua kali.
        assertEquals(HttpStatusCode.Conflict, client.kirim("/donasi/${d.id}/lapor", lapor, pelapor[0]).status)
        assertEquals(1, tampil(), "lima orang belum cukup")

        client.kirim("/donasi/${d.id}/lapor", lapor, pelapor[5])
        assertEquals(0, tampil())
        assertEquals(HttpStatusCode.NotFound, client.ambil("/donasi/${d.id}", pelapor[6]).status)
        assertEquals(HttpStatusCode.Conflict, client.kirim("/donasi/${d.id}/pengajuan", AjukanRequest(), pelapor[6]).status)
        assertTrue(client.ambil("/donasi/${d.id}", donatur).body<DonasiDto>().disembunyikan)
        assertContains(client.judulNotifikasi(donatur), "Panganmu sedang diperiksa")

        val admin = client.admin()
        assertEquals(6, client.ambil("/admin/api/laporan", admin).body<List<LaporanAdmin>>().size)
        assertEquals(HttpStatusCode.NoContent, client.kirim("/admin/api/pangan/${d.id}/pulihkan", token = admin).status)
        assertEquals(1, tampil())
        // Laporan lama sudah ditutup: satu laporan baru tidak langsung menyembunyikannya lagi.
        client.kirim("/donasi/${d.id}/lapor", lapor, pelapor[6])
        assertEquals(1, tampil())
    }

    @Test
    fun `pengelola menghapus pangan dan memblokir akun`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT")
        val a = client.bagikan(donatur)
        val aju = client.minta(penerima, a.id)
        val admin = client.admin()

        assertEquals(HttpStatusCode.NoContent, client.kirim("/admin/api/pangan/${a.id}/hapus", token = admin).status)
        assertEquals("DIHAPUS", client.ambil("/donasi/${a.id}", donatur).body<DonasiDto>().status)
        assertEquals("DIBATALKAN", client.ambil("/pengajuan/${aju.id}", penerima).body<PengajuanDto>().status)

        val b = client.bagikan(donatur)
        val ajuB = client.minta(penerima, b.id)
        client.kirim("/pengajuan/${ajuB.id}/setujui", token = donatur)
        client.kirim("/pengajuan/${ajuB.id}/lapor", LaporRequest("Meminta uang"), penerima)
        val laporan = client.ambil("/admin/api/laporan", admin).body<List<LaporanAdmin>>().single { it.jenis == "ORANG" }
        val idDonatur = assertNotNull(laporan.terlapor).id

        assertEquals(HttpStatusCode.NoContent, client.kirim("/admin/api/pengguna/$idDonatur/blokir", token = admin).status)
        val ditolak = client.ambil("/me", donatur)
        assertEquals(HttpStatusCode.Unauthorized, ditolak.status)
        assertContains(ditolak.bodyAsText(), "dihentikan pengelola")
        assertEquals(HttpStatusCode.Forbidden, client.kirim("/auth/masuk", MasukRequest("081111111111", "rahasia123")).status)
        assertEquals("DIBATALKAN", client.ambil("/pengajuan/${ajuB.id}", penerima).body<PengajuanDto>().status)

        client.kirim("/admin/api/pengguna/$idDonatur/buka", token = admin)
        assertEquals(HttpStatusCode.OK, client.kirim("/auth/masuk", MasukRequest("081111111111", "rahasia123")).status)
    }

    @Test
    fun `halaman pengelola tertutup untuk yang bukan pengelola`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")

        assertEquals(HttpStatusCode.Unauthorized, client.get("/admin/api/laporan").status)
        // Token pengguna biasa tidak berlaku di sini, dan token pengelola tidak berlaku di app.
        assertEquals(HttpStatusCode.Unauthorized, client.ambil("/admin/api/laporan", donatur).status)
        assertEquals(HttpStatusCode.Unauthorized, client.ambil("/me", client.admin()).status)
        assertContains(client.get("/admin").bodyAsText(), "Pengelola SemPat")
        repeat(8) { client.kirim("/admin/api/masuk", MasukAdminRequest("tebakan-$it")) }
        assertEquals(HttpStatusCode.TooManyRequests, client.kirim("/admin/api/masuk", MasukAdminRequest(SANDI_ADMIN)).status)
    }

    @Test
    fun `tanpa ADMIN_PASSWORD halaman pengelola tidak ada`() = testApplication {
        val client = siapkan(adminPassword = null)
        assertEquals(HttpStatusCode.NotFound, client.get("/admin").status)
        assertEquals(HttpStatusCode.NotFound, client.kirim("/admin/api/masuk", MasukAdminRequest("")).status)
    }

    @Test
    fun `ganti nama dan password, HP lain ikut keluar`() = testApplication {
        val client = siapkan()
        val lama = client.daftar("081111111111", "Ratna", "DONOR")
        assertEquals("Ratna Dewi", client.taruh("/me/nama", UbahNamaRequest("  Ratna   Dewi "), lama).body<ProfilDto>().nama)
        assertEquals(HttpStatusCode.BadRequest, client.taruh("/me/nama", UbahNamaRequest("-"), lama).status)

        assertEquals(HttpStatusCode.BadRequest, client.taruh("/me/password", GantiPasswordRequest("sandibaru1", "salah"), lama).status)
        Thread.sleep(1100) // waktu di token hanya sampai detik
        val baru = client.taruh("/me/password", GantiPasswordRequest("sandibaru1", "rahasia123"), lama).body<SesiResponse>().token
        assertEquals(HttpStatusCode.Unauthorized, client.ambil("/me", lama).status)
        assertEquals(HttpStatusCode.OK, client.ambil("/me", baru).status)
        assertEquals(HttpStatusCode.Unauthorized, client.kirim("/auth/masuk", MasukRequest("081111111111", "rahasia123")).status)
        assertEquals(HttpStatusCode.OK, client.kirim("/auth/masuk", MasukRequest("081111111111", "sandibaru1")).status)
    }

    @Test
    fun `hapus akun mengosongkan data pribadi dan nomornya bisa dipakai lagi`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT")
        val selesai = client.bagikan(donatur)
        val ajuSelesai = client.minta(penerima, selesai.id)
        client.kirim("/pengajuan/${ajuSelesai.id}/setujui", token = donatur)
        client.kirim("/pengajuan/${ajuSelesai.id}/diterima", token = penerima)
        val berjalan = client.minta(penerima, client.bagikan(donatur).id)

        assertEquals(HttpStatusCode.BadRequest, client.kirim("/me/hapus", HapusAkunRequest("salah"), donatur).status)
        assertEquals(HttpStatusCode.NoContent, client.kirim("/me/hapus", HapusAkunRequest("rahasia123"), donatur).status)

        assertEquals(HttpStatusCode.Unauthorized, client.ambil("/me", donatur).status)
        assertEquals("DIBATALKAN", client.ambil("/pengajuan/${berjalan.id}", penerima).body<PengajuanDto>().status)
        val riwayat = client.ambil("/pengajuan/${ajuSelesai.id}", penerima).body<PengajuanDto>()
        assertEquals("Akun dihapus", assertNotNull(riwayat.donasi).namaDonatur)
        assertEquals("-", riwayat.donasi.alamatAmbil)
        assertNull(riwayat.noHpKontak)
        client.daftar("081111111111", "Ratna Baru", "DONOR")
    }

    @Test
    fun `menebak password ditahan setelah sepuluh kali salah`() = testApplication {
        val client = siapkan()
        client.daftar("081111111111", "Ratna", "DONOR")
        repeat(10) { client.kirim("/auth/masuk", MasukRequest("081111111111", "tebakan$it")) }
        assertEquals(HttpStatusCode.TooManyRequests, client.kirim("/auth/masuk", MasukRequest("081111111111", "rahasia123")).status)
    }

    @Test
    fun `minta bantuan sampai ke pengelola dan notifikasi bisa dibaca semua`() = testApplication {
        val client = siapkan()
        val donatur = client.daftar("081111111111", "Ratna", "DONOR")
        val penerima = client.daftar("082222222222", "Siti", "RECIPIENT")
        client.minta(penerima, client.bagikan(donatur).id)

        assertEquals(HttpStatusCode.BadRequest, client.kirim("/me/bantuan", LaporRequest("Lainnya", " "), penerima).status)
        client.kirim("/me/bantuan", LaporRequest("Lainnya", "Peta tidak muncul"), penerima)
        val masuk = client.ambil("/admin/api/laporan", client.admin()).body<List<LaporanAdmin>>().single()
        assertEquals("Peta tidak muncul", masuk.keterangan)
        assertEquals("6282222222222", masuk.noHpPelapor)

        client.kirim("/notifikasi/baca-semua", token = donatur)
        assertTrue(client.ambil("/notifikasi", donatur).body<List<NotifikasiDto>>().all { it.dibaca })
    }

    private companion object {
        const val SANDI_ADMIN = "sandi-admin-test"
    }
}
