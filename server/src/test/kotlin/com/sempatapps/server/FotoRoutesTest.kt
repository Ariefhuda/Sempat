package com.sempatapps.server

import com.sempatapps.server.auth.AuthService
import com.sempatapps.server.auth.CekOtpRequest
import com.sempatapps.server.auth.CekOtpResponse
import com.sempatapps.server.auth.DaftarRequest
import com.sempatapps.server.auth.KirimOtpRequest
import com.sempatapps.server.auth.KirimOtpResponse
import com.sempatapps.server.auth.LokasiDto
import com.sempatapps.server.auth.SesiResponse
import com.sempatapps.server.auth.TokenService
import com.sempatapps.server.db.SEMUA_TABEL
import com.sempatapps.server.profil.ProfilDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction
import java.io.File
import java.nio.file.Files
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FotoRoutesTest {

    private val folder: File = Files.createTempDirectory("foto-test").toFile()

    /** JPEG terkecil yang dikenali dari byte awalnya. */
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4)

    private fun ApplicationTestBuilder.siapkan(): HttpClient {
        val db = Database.connect("jdbc:h2:mem:${UUID.randomUUID()};MODE=MySQL;DB_CLOSE_DELAY=-1", "org.h2.Driver")
        transaction(db) { SchemaUtils.create(*SEMUA_TABEL) }
        val tokens = TokenService("rahasia-test")
        val auth = AuthService(db, tokens, nikSecret = "nik-test", otpDevMode = true)
        application { module(Layanan.buat(db, tokens, auth, folder)) }
        return createClient { install(ContentNegotiation) { json() } }
    }

    private suspend fun HttpClient.daftar(): String {
        val noHp = "0812" + (10000000..99999999).random()
        val kode = assertNotNull(post("/auth/otp/kirim") { contentType(ContentType.Application.Json); setBody(KirimOtpRequest(noHp)) }.body<KirimOtpResponse>().kodeDev)
        val verif = post("/auth/otp/cek") { contentType(ContentType.Application.Json); setBody(CekOtpRequest(noHp, kode)) }.body<CekOtpResponse>().tokenVerifikasi
        val req = DaftarRequest(verif, "DONOR", "1271051205980001", "Budi", "12-05-1998", "KOTA MEDAN", LokasiDto(3.59, 98.67, "Jl. Contoh"), "rahasia123")
        return post("/auth/daftar") { contentType(ContentType.Application.Json); setBody(req) }.body<SesiResponse>().token
    }

    @Test
    fun gantiLaluHapusFotoProfil() = testApplication {
        val client = siapkan()
        val token = client.daftar()

        val p1 = client.put("/me/foto") { bearerAuth(token); contentType(ContentType.Image.JPEG); setBody(jpeg) }.body<ProfilDto>()
        val url1 = assertNotNull(p1.fotoUrl)
        assertTrue(url1.startsWith("/foto/") && url1.endsWith(".jpg"))
        // Foto bisa dibuka tanpa token dan isinya sama persis.
        assertContentEquals(jpeg, client.get(url1).readRawBytes())

        // Ganti foto: alamat baru, file lama dihapus dari disk.
        val url2 = assertNotNull(client.put("/me/foto") { bearerAuth(token); contentType(ContentType.Image.JPEG); setBody(jpeg) }.body<ProfilDto>().fotoUrl)
        assertTrue(url1 != url2)
        assertEquals(HttpStatusCode.NotFound, client.get(url1).status)
        assertEquals(url2, client.get("/me") { bearerAuth(token) }.body<ProfilDto>().fotoUrl)

        assertNull(client.delete("/me/foto") { bearerAuth(token) }.body<ProfilDto>().fotoUrl)
        assertEquals(HttpStatusCode.NotFound, client.get(url2).status)
    }

    @Test
    fun tolakBukanGambarDanTanpaToken() = testApplication {
        val client = siapkan()
        val token = client.daftar()
        val teks = client.put("/me/foto") { bearerAuth(token); contentType(ContentType.Image.JPEG); setBody("bukan gambar".toByteArray()) }
        assertEquals(HttpStatusCode.UnsupportedMediaType, teks.status)
        assertEquals(HttpStatusCode.Unauthorized, client.put("/me/foto") { setBody(jpeg) }.status)
        // Nama file aneh (coba keluar folder) ditolak.
        assertEquals(HttpStatusCode.NotFound, client.get("/foto/..%2F..%2Fetc%2Fpasswd").status)
    }

    @Test
    fun unggahFotoUmum() = testApplication {
        val client = siapkan()
        val token = client.daftar()
        val res = client.post("/foto") { bearerAuth(token); contentType(ContentType.Image.JPEG); setBody(jpeg) }
        assertEquals(HttpStatusCode.Created, res.status)
        val url = res.body<FotoTersimpan>().url
        assertContentEquals(jpeg, client.get(url).readRawBytes())
    }
}
