package com.sempatapps.data.location

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

data class Koordinat(val latitude: Double, val longitude: Double)

/** Alamat dari satu titik di peta, mis. "Jalan Dr. Mansyur No. 9, Padang Bulan, Medan Baru, Kota Medan". */
data class AlamatTitik(val teks: String, val kota: String)

/**
 * Cari koordinat dari alamat dan sebaliknya, pakai data OpenStreetMap lewat Nominatim.
 *
 * Aturan pemakaian Nominatim (operations.osmfoundation.org/policies/nominatim):
 * - wajib mengirim User-Agent yang jelas (di sini identitas app, bukan data pribadi);
 * - maksimal 1 permintaan per detik, jadi permintaan diantrikan.
 *
 * Semua fungsi mengembalikan null kalau tidak ketemu atau gagal (misalnya tidak ada internet).
 */
@Singleton
class AlamatGeocoder @Inject constructor() {

    private val client = HttpClient(OkHttp) {
        install(HttpTimeout) {
            requestTimeoutMillis = 10_000
            connectTimeoutMillis = 5_000
        }
    }
    private val json = Json { ignoreUnknownKeys = true }
    private val antrean = Mutex()
    private var terakhirMs = 0L

    /**
     * Koordinat dari nama tempat atau alamat, mis. "KOTA MEDAN" atau "Jl Setia Budi 5, Medan".
     * [dekat] membuat hasil di sekitar titik itu didahulukan ("Jl. Sudirman" ada di hampir semua kota).
     */
    suspend fun cari(alamat: String, dekat: Koordinat? = null): Koordinat? {
        if (alamat.isBlank()) return null
        val teks = ambil("search") {
            parameter("q", alamat)
            parameter("format", "json")
            parameter("limit", 1)
            parameter("countrycodes", "id")
            dekat?.let {
                parameter("viewbox", "${it.longitude - 0.3},${it.latitude + 0.3},${it.longitude + 0.3},${it.latitude - 0.3}")
            }
        } ?: return null
        val hasil = runCatching { json.decodeFromString<List<HasilCari>>(teks) }.getOrNull()
        return hasil?.firstOrNull()?.let { Koordinat(it.lat.toDouble(), it.lon.toDouble()) }
    }

    /** Alamat yang dikenali OpenStreetMap untuk satu titik di peta. */
    suspend fun alamatDari(latitude: Double, longitude: Double): AlamatTitik? {
        val teks = ambil("reverse") {
            parameter("lat", latitude)
            parameter("lon", longitude)
            parameter("format", "jsonv2")
            parameter("addressdetails", 1)
            parameter("zoom", 18)
        } ?: return null
        return runCatching { susunAlamat(json.decodeFromString<HasilBalik>(teks)) }.getOrNull()
    }

    private suspend fun ambil(jalur: String, atur: HttpRequestBuilder.() -> Unit): String? =
        antrean.withLock {
            val sisa = JEDA_MS - (System.currentTimeMillis() - terakhirMs)
            if (sisa > 0) delay(sisa)
            try {
                client.get("$BASE/$jalur") {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    header(HttpHeaders.AcceptLanguage, "id")
                    atur()
                }.bodyAsText()
            } catch (_: Exception) {
                null
            } finally {
                terakhirMs = System.currentTimeMillis()
            }
        }

    @Serializable
    private data class HasilCari(val lat: String, val lon: String)

    @Serializable
    internal data class HasilBalik(val name: String = "", val address: Map<String, String> = emptyMap())

    internal companion object {
        private const val BASE = "https://nominatim.openstreetmap.org"
        private const val JEDA_MS = 1_100L

        // Identitas app saja. Jangan isi dengan nama atau email pribadi.
        private const val USER_AGENT = "com.sempatapps.app/1.0 (Android)"

        /**
         * Urutannya selalu: jalan (dan nomor) dulu, baru wilayah. Server memotong bagian pertama
         * waktu menampilkan lokasi ke orang yang belum disetujui, jadi urutan ini jangan diubah.
         */
        fun susunAlamat(hasil: HasilBalik): AlamatTitik? {
            val a = hasil.address
            fun pertama(vararg kunci: String) = kunci.firstNotNullOfOrNull { a[it]?.takeIf(String::isNotBlank) }

            val nomor = a["house_number"]?.let { " No. $it" }.orEmpty()
            val jalan = pertama("road", "pedestrian", "residential")?.plus(nomor)
                ?: hasil.name.ifBlank { "Titik di peta" }
            val kota = pertama("city", "county", "town", "regency", "municipality", "state") ?: return null
            val wilayah = listOfNotNull(
                pertama("neighbourhood", "suburb", "village", "quarter", "hamlet"),
                pertama("city_district", "district", "subdistrict", "municipality"),
                kota,
            )
            return AlamatTitik(teks = (listOf(jalan) + wilayah).distinct().joinToString(", "), kota = kota)
        }
    }
}
