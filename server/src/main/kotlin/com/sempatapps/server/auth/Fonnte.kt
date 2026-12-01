package com.sempatapps.server.auth

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Kirim pesan WhatsApp lewat Fonnte (https://fonnte.com).
 * Token didapat dari dashboard Fonnte setelah HP pengirim di-scan QR, lalu diisi di .env (FONNTE_TOKEN).
 */
class Fonnte(private val token: String) {
    private val log = LoggerFactory.getLogger(Fonnte::class.java)
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    /** @return true kalau Fonnte menerima pesannya. */
    fun kirim(noHp: String, pesan: String): Boolean {
        val form = "target=${encode(noHp)}&message=${encode(pesan)}"
        val request = HttpRequest.newBuilder(URI("https://api.fonnte.com/send"))
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", token)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build()

        return try {
            val response = http.send(request, HttpResponse.BodyHandlers.ofString())
            // Fonnte tetap menjawab 200 walau gagal, jadi yang dicek isi "status"-nya.
            val berhasil = Json.parseToJsonElement(response.body())
                .jsonObject["status"]?.jsonPrimitive?.booleanOrNull == true
            if (!berhasil) log.warn("Fonnte menolak pesan ke {}: {}", noHp, response.body())
            berhasil
        } catch (e: Exception) {
            log.warn("Gagal menghubungi Fonnte", e)
            false
        }
    }

    private fun encode(teks: String) = URLEncoder.encode(teks, Charsets.UTF_8)
}
