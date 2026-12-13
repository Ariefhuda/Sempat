package com.sempatapps.data.remote

import com.sempatapps.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Error yang pesannya sudah siap ditampilkan ke pengguna. [kode] = kode HTTP, 0 kalau tidak sampai ke server. */
class ApiException(message: String, val kode: Int = 0) : Exception(message)

/** Semua panggilan ke server SEMPAT. Layar memakainya lewat [com.sempatapps.data.repository.SempatRepository]. */
@Singleton
class SempatApi @Inject constructor(private val client: HttpClient) {

    // ---------- Daftar dan masuk ----------

    suspend fun kirimOtp(noHp: String): KirimOtpResponse = post("auth/otp/kirim", KirimOtpRequest(noHp)).body()

    suspend fun cekOtp(noHp: String, kode: String): CekOtpResponse = post("auth/otp/cek", CekOtpRequest(noHp, kode)).body()

    suspend fun daftar(request: DaftarRequest): SesiResponse = post("auth/daftar", request).body()

    suspend fun masuk(noHp: String, password: String): SesiResponse = post("auth/masuk", MasukRequest(noHp, password)).body()

    suspend fun kirimOtpMasuk(noHp: String): KirimOtpResponse = post("auth/masuk/otp/kirim", KirimOtpRequest(noHp)).body()

    suspend fun masukPakaiOtp(noHp: String, kode: String): SesiResponse = post("auth/masuk/otp", CekOtpRequest(noHp, kode)).body()

    // ---------- Akun ----------

    suspend fun profilSaya(token: String): ProfilDto = get("me", token).body()

    suspend fun ubahNama(token: String, nama: String): ProfilDto =
        panggil(HttpMethod.Put, "me/nama", token) { json(UbahNamaRequest(nama)) }.body()

    /** @return sesi baru; token yang lama tidak berlaku lagi. */
    suspend fun gantiPassword(token: String, isi: GantiPasswordRequest): SesiResponse =
        panggil(HttpMethod.Put, "me/password", token) { json(isi) }.body()

    suspend fun hapusAkun(token: String, password: String) {
        post("me/hapus", HapusAkunRequest(password), token)
    }

    /** Ganti foto profil. [jpeg] = isi file JPEG (sudah diperkecil di HP). */
    suspend fun gantiFotoProfil(token: String, jpeg: ByteArray): ProfilDto =
        panggil(HttpMethod.Put, "me/foto", token) { gambar(jpeg) }.body()

    suspend fun hapusFotoProfil(token: String): ProfilDto = panggil(HttpMethod.Delete, "me/foto", token).body()

    /** Ganti alamat/titik lokasi akun. */
    suspend fun ubahLokasi(token: String, lokasi: LokasiDto): ProfilDto =
        panggil(HttpMethod.Put, "me/lokasi", token) { json(lokasi) }.body()

    suspend fun daftarkanPerangkat(token: String, tokenHp: String) {
        panggil(HttpMethod.Put, "me/perangkat", token) { json(PerangkatRequest(tokenHp)) }
    }

    suspend fun hapusPerangkat(token: String, tokenHp: String) {
        panggil(HttpMethod.Delete, "me/perangkat", token) { json(PerangkatRequest(tokenHp)) }
    }

    /** null = penerima belum pernah menulis kebutuhannya. */
    suspend fun kebutuhanSaya(token: String): KebutuhanDto? =
        get("me/kebutuhan", token).takeIf { it.status != HttpStatusCode.NoContent }?.body()

    suspend fun ubahKebutuhan(token: String, isi: KebutuhanDto): KebutuhanDto =
        panggil(HttpMethod.Put, "me/kebutuhan", token) { json(isi) }.body()

    // ---------- Sekitar ----------

    suspend fun orangSekitar(token: String, lat: Double?, lng: Double?, radiusKm: Int): List<OrangSekitarDto> =
        get("sekitar", token) { titik(lat, lng, radiusKm) }.body()

    suspend fun donasiTerdekat(token: String, lat: Double?, lng: Double?, radiusKm: Int): List<DonasiDto> =
        get("donasi", token) { titik(lat, lng, radiusKm) }.body()

    // ---------- Donasi (donatur) ----------

    suspend fun donasiSaya(token: String): List<DonasiDto> = get("donasi/saya", token).body()

    suspend fun ringkasanDonatur(token: String): RingkasanDonaturDto = get("donasi/saya/ringkasan", token).body()

    suspend fun donasi(token: String, id: String): DonasiDto = get("donasi/$id", token).body()

    suspend fun buatDonasi(token: String, request: BuatDonasiRequest): DonasiDto = post("donasi", request, token).body()

    suspend fun batalkanDonasi(token: String, id: String): DonasiDto = post("donasi/$id/batal", token = token).body()

    /** Tambah atau majukan batas waktu ambil. Pangan yang waktunya habis tampil lagi. */
    suspend fun ubahWaktu(token: String, id: String, batasAmbil: String): DonasiDto =
        panggil(HttpMethod.Put, "donasi/$id/waktu", token) { json(UbahWaktuRequest(batasAmbil)) }.body()

    suspend fun unggahFoto(token: String, jpeg: ByteArray): String =
        panggil(HttpMethod.Post, "foto", token) { gambar(jpeg) }.body<FotoTersimpan>().url

    suspend fun cekPangan(token: String, jpeg: ByteArray, nama: String, kategori: String): SaranPanganDto =
        panggil(HttpMethod.Post, "ai/cek-pangan", token) {
            parameter("nama", nama)
            parameter("kategori", kategori)
            gambar(jpeg)
            // AI bisa menjawab agak lama, jangan diputus di 15 detik seperti panggilan biasa.
            timeout { requestTimeoutMillis = 60_000 }
        }.body()

    // ---------- Permintaan ----------

    suspend fun permintaanUntuk(token: String, donasiId: String): List<PengajuanDto> = get("donasi/$donasiId/pengajuan", token).body()

    suspend fun mintaPangan(token: String, donasiId: String, catatan: String): PengajuanDto =
        post("donasi/$donasiId/pengajuan", AjukanRequest(catatan), token).body()

    suspend fun permintaanSaya(token: String): List<PengajuanDto> = get("pengajuan/saya", token).body()

    suspend fun permintaan(token: String, id: String): PengajuanDto = get("pengajuan/$id", token).body()

    /** [aksi] = setujui | tolak | diserahkan | tidak-datang (donatur), diterima | batal (penerima). */
    suspend fun jawabPermintaan(token: String, id: String, aksi: String): PengajuanDto = post("pengajuan/$id/$aksi", token = token).body()

    // ---------- Chat dan notifikasi ----------

    suspend fun daftarChat(token: String): List<PercakapanDto> = get("chat", token).body()

    suspend fun bukaChat(token: String, pengajuanId: String): IsiPercakapanDto = get("chat/$pengajuanId", token).body()

    suspend fun kirimPesan(token: String, pengajuanId: String, isi: String): PesanDto =
        post("chat/$pengajuanId", KirimPesanRequest(isi), token).body()

    suspend fun notifikasiSaya(token: String): List<NotifikasiDto> = get("notifikasi", token).body()

    suspend fun tandaiNotifikasiDibaca(token: String, id: String) {
        post("notifikasi/$id/baca", token = token)
    }

    suspend fun tandaiSemuaNotifikasiDibaca(token: String) {
        post("notifikasi/baca-semua", token = token)
    }

    // ---------- Laporan ----------

    suspend fun laporPangan(token: String, donasiId: String, isi: LaporRequest) {
        post("donasi/$donasiId/lapor", isi, token)
    }

    suspend fun laporOrang(token: String, pengajuanId: String, isi: LaporRequest) {
        post("pengajuan/$pengajuanId/lapor", isi, token)
    }

    suspend fun hubungiPengelola(token: String, isi: LaporRequest) {
        post("me/bantuan", isi, token)
    }

    // ---------- Bantuan internal ----------

    private fun HttpRequestBuilder.titik(lat: Double?, lng: Double?, radiusKm: Int) {
        if (lat != null && lng != null) {
            parameter("lat", lat)
            parameter("lng", lng)
        }
        parameter("radiusKm", radiusKm)
    }

    private fun HttpRequestBuilder.gambar(jpeg: ByteArray) {
        contentType(ContentType.Image.JPEG)
        setBody(jpeg)
    }

    private inline fun <reified T : Any> HttpRequestBuilder.json(isi: T) {
        contentType(ContentType.Application.Json)
        setBody(isi)
    }

    private suspend fun get(path: String, token: String, atur: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
        panggil(HttpMethod.Get, path, token, atur)

    private suspend inline fun <reified T : Any> post(path: String, isi: T, token: String? = null): HttpResponse =
        panggil(HttpMethod.Post, path, token) { json(isi) }

    private suspend fun post(path: String, token: String): HttpResponse = panggil(HttpMethod.Post, path, token)

    private suspend fun panggil(
        metode: HttpMethod,
        path: String,
        token: String?,
        atur: HttpRequestBuilder.() -> Unit = {},
    ): HttpResponse {
        val response = try {
            client.request(path) {
                method = metode
                if (token != null) header(HttpHeaders.Authorization, "Bearer $token")
                atur()
            }
        } catch (_: IOException) {
            throw ApiException("Tidak bisa terhubung ke server. Cek koneksi internetmu.")
        }
        if (!response.status.isSuccess()) {
            val pesan = runCatching { response.body<ErrorResponse>().pesan }.getOrNull()
            throw ApiException(pesan ?: "Server sedang bermasalah. Coba lagi sebentar lagi.", response.status.value)
        }
        return response
    }
}

/** "/foto/abc.jpg" → "https://api-…/foto/abc.jpg" (alamat server dari BuildConfig.API_URL). */
fun alamatFoto(path: String): String =
    if (path.startsWith("http")) path else BuildConfig.API_URL.trimEnd('/') + "/" + path.trimStart('/')
