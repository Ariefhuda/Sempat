package com.sempatapps.server.push

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.sempatapps.server.db.Perangkat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.KeyFactory
import java.security.interfaces.RSAPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Firebase Cloud Messaging lewat HTTP v1, tanpa Firebase Admin SDK (cukup dua request biasa).
 *
 * Kuncinya file JSON "service account" dari Firebase Console. Isinya RAHASIA: hanya ditaruh di
 * environment variable FIREBASE_SERVICE_ACCOUNT, jangan pernah di-commit atau dimasukkan ke app.
 */
class Fcm(
    private val db: Database,
    private val projectId: String,
    private val email: String,
    private val kunci: RSAPrivateKey,
) : PengirimPush {

    private val log = LoggerFactory.getLogger(Fcm::class.java)
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    private val antrean = Executors.newSingleThreadExecutor { Thread(it, "push").apply { isDaemon = true } }
    private var tokenAkses: Pair<String, Instant>? = null

    override fun kirim(userId: UUID, isi: IsiPush) {
        antrean.execute {
            try {
                val perangkat = transaction(db) {
                    Perangkat.selectAll().where { Perangkat.userId eq userId }.map { it[Perangkat.token] }
                }
                perangkat.forEach { kirimKe(it, isi) }
            } catch (e: Exception) {
                log.warn("Push gagal dikirim: {}", e.message)
            }
        }
    }

    private fun kirimKe(perangkat: String, isi: IsiPush) {
        // Hanya "data" (tanpa "notification"), supaya app sendiri yang menggambar notifikasinya:
        // tampilannya sama waktu app terbuka maupun tertutup, dan menekannya membuka layar yang tepat.
        val body = buildJsonObject {
            putJsonObject("message") {
                put("token", perangkat)
                putJsonObject("data") {
                    put("judul", isi.judul)
                    put("pesan", isi.pesan)
                    isi.tujuan?.let { put("tujuan", it) }
                }
                putJsonObject("android") { put("priority", "HIGH") }
            }
        }
        val request = HttpRequest.newBuilder(URI("https://fcm.googleapis.com/v1/projects/$projectId/messages:send"))
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", "Bearer ${ambilTokenAkses()}")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        when {
            response.statusCode() in 200..299 -> Unit
            // App sudah dihapus dari HP itu / token diganti: buang supaya tidak dicoba terus.
            "UNREGISTERED" in response.body() ->
                transaction(db) { Perangkat.deleteWhere { token eq perangkat } }
            else -> log.warn("FCM menolak push (HTTP {})", response.statusCode())
        }
    }

    /** Token Google berlaku 1 jam; dipakai ulang sampai hampir habis. */
    private fun ambilTokenAkses(): String {
        tokenAkses?.let { (token, habis) -> if (habis > Instant.now()) return token }
        val sekarang = Instant.now()
        val jwt = JWT.create()
            .withIssuer(email)
            .withAudience(URL_TOKEN)
            .withClaim("scope", "https://www.googleapis.com/auth/firebase.messaging")
            .withIssuedAt(Date.from(sekarang))
            .withExpiresAt(Date.from(sekarang + Duration.ofHours(1)))
            .sign(Algorithm.RSA256(null, kunci))
        val form = "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", Charsets.UTF_8) + "&assertion=$jwt"
        val response = http.send(
            HttpRequest.newBuilder(URI(URL_TOKEN))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        check(response.statusCode() == 200) { "Google menolak service account (HTTP ${response.statusCode()})" }
        val json = Json.parseToJsonElement(response.body()).jsonObject
        val token = json.getValue("access_token").jsonPrimitive.content
        tokenAkses = token to sekarang.plusSeconds(json.getValue("expires_in").jsonPrimitive.long - 120)
        return token
    }

    companion object {
        private const val URL_TOKEN = "https://oauth2.googleapis.com/token"

        /** @param isi JSON service account, boleh mentah atau base64 (lebih aman disalin ke Railway). */
        fun dariServiceAccount(db: Database, isi: String): Fcm {
            val teks = isi.trim().let { if (it.startsWith("{")) it else String(Base64.getMimeDecoder().decode(it)) }
            val json = Json.parseToJsonElement(teks).jsonObject
            val pem = json.getValue("private_key").jsonPrimitive.content
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
            val kunci = KeyFactory.getInstance("RSA")
                .generatePrivate(PKCS8EncodedKeySpec(Base64.getMimeDecoder().decode(pem))) as RSAPrivateKey
            return Fcm(
                db,
                projectId = json.getValue("project_id").jsonPrimitive.content,
                email = json.getValue("client_email").jsonPrimitive.content,
                kunci = kunci,
            )
        }
    }
}
