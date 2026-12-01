package com.sempatapps.presentation.akun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sempatapps.data.local.SessionStore
import com.sempatapps.data.location.AlamatGeocoder
import com.sempatapps.data.remote.LokasiDto
import com.sempatapps.data.remote.ProfilDto
import com.sempatapps.data.remote.SempatApi
import com.sempatapps.data.remote.alamatFoto
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

/**
 * Data akun dari sesi login, dipakai bersama layar donatur dan penerima.
 *
 * Foto profil disimpan di dua tempat:
 * - server (sumber utama): file di folder foto server, alamatnya di kolom users.foto_profil.
 *   Jadi foto ikut muncul kalau masuk di HP lain.
 * - HP (`files/foto_profil.jpg`): salinan supaya foto langsung tampil, tetap ada saat offline,
 *   dan tidak hilang kalau unggah gagal (dicoba lagi waktu app dibuka berikutnya).
 */
@HiltViewModel
class AkunViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionStore: SessionStore,
    private val api: SempatApi,
    private val geocoder: AlamatGeocoder,
) : ViewModel() {

    /** Nama dari sesi login; kosong kalau belum termuat. */
    private val _nama = MutableStateFlow("")
    val nama = _nama.asStateFlow()

    /** Profil lengkap dari server (nomor HP, kota, alamat). null = belum termuat / server tidak bisa dihubungi. */
    private val _profil = MutableStateFlow<ProfilDto?>(null)
    val profil = _profil.asStateFlow()

    /** Yang ditampilkan di avatar: File (salinan di HP), String (alamat foto di server), atau null (avatar bawaan). */
    private val _foto = MutableStateFlow<Any?>(null)
    val foto = _foto.asStateFlow()

    private val _sedangProses = MutableStateFlow(false)
    val sedangProses = _sedangProses.asStateFlow()

    /** Pesan singkat untuk ditampilkan (Toast). Dibaca sekali lalu [pesanDitampilkan]. */
    private val _pesan = MutableStateFlow<String?>(null)
    val pesan = _pesan.asStateFlow()

    private val fileFoto get() = File(context.filesDir, FILE_FOTO)
    private val fileBelumTerunggah get() = File(context.filesDir, FILE_BELUM_TERUNGGAH)
    /** Alamat foto server terakhir, supaya saat offline avatar tetap tampil dari cache Coil. */
    private val fileAlamatTerakhir get() = File(context.filesDir, FILE_ALAMAT_TERAKHIR)

    init {
        viewModelScope.launch {
            _foto.value = withContext(Dispatchers.IO) {
                when {
                    fileBelumTerunggah.exists() && fileFoto.exists() -> fileFoto
                    fileAlamatTerakhir.exists() -> fileAlamatTerakhir.readText().ifBlank { null }
                    else -> null
                }
            }
            val sesi = sessionStore.ambil() ?: return@launch
            _nama.value = sesi.nama
            val profil = runCatching { api.profilSaya(sesi.token) }.getOrNull() ?: return@launch
            setProfil(profil)
            // Unggah ulang foto yang tadinya gagal terkirim (mis. waktu offline).
            if (fileBelumTerunggah.exists() && fileFoto.exists()) unggah(sesi.token, fileFoto.readBytes())
        }
    }

    fun pesanDitampilkan() {
        _pesan.value = null
    }

    /** Foto dari galeri/kamera → diperkecil, disimpan di HP, lalu diunggah ke server. */
    fun gantiFoto(uri: Uri) {
        viewModelScope.launch {
            _sedangProses.value = true
            val jpeg = withContext(Dispatchers.IO) { runCatching { perkecil(uri) }.getOrNull() }
            if (jpeg == null) {
                _pesan.value = "Foto tidak bisa dibuka. Coba foto lain."
                _sedangProses.value = false
                return@launch
            }
            withContext(Dispatchers.IO) {
                fileFoto.writeBytes(jpeg)
                fileBelumTerunggah.createNewFile()
            }
            // File baru dengan nama sama: buat objek File baru supaya avatar memuat ulang.
            _foto.value = File(fileFoto.path)
            sessionStore.ambil()?.let { unggah(it.token, jpeg) }
            _sedangProses.value = false
        }
    }

    fun hapusFoto() {
        viewModelScope.launch {
            _sedangProses.value = true
            val sesi = sessionStore.ambil()
            val hasil = sesi?.let { runCatching { api.hapusFotoProfil(it.token) } }
            if (hasil?.isSuccess == true) {
                hapusSalinanFoto()
                setProfil(hasil.getOrThrow())
            } else {
                _pesan.value = hasil?.exceptionOrNull()?.message ?: "Gagal menghapus foto"
            }
            _sedangProses.value = false
        }
    }

    /**
     * Ganti alamat akun (alamat usaha donatur / alamat penerima). Titiknya dicari dari teks alamat
     * lewat OpenStreetMap; kalau tidak ketemu, titik lama dipakai supaya alamat tetap tersimpan.
     */
    fun ubahAlamat(alamat: String) {
        val bersih = alamat.trim()
        if (bersih.isEmpty()) return
        viewModelScope.launch {
            val sesi = sessionStore.ambil() ?: return@launch
            val lama = _profil.value?.lokasi
            val titik = geocoder.cari(bersih)
            val lat = titik?.latitude ?: lama?.latitude
            val lng = titik?.longitude ?: lama?.longitude
            if (lat == null || lng == null) {
                _pesan.value = "Alamat tidak ditemukan di peta. Coba tulis lebih lengkap."
                return@launch
            }
            runCatching { api.ubahLokasi(sesi.token, LokasiDto(lat, lng, bersih, lama?.patokan.orEmpty())) }
                .onSuccess { setProfil(it) }
                .onFailure { _pesan.value = it.message ?: "Gagal menyimpan alamat" }
        }
    }

    /** Hapus sesi dan data akun di HP ini, lalu [selesai] dipanggil (pindah ke halaman awal). */
    fun keluar(selesai: () -> Unit) {
        viewModelScope.launch {
            sessionStore.hapus()
            hapusSalinanFoto()
            selesai()
        }
    }

    private suspend fun unggah(token: String, jpeg: ByteArray) {
        runCatching { api.gantiFotoProfil(token, jpeg) }
            .onSuccess {
                fileBelumTerunggah.delete()
                setProfil(it, tetapPakaiSalinan = true)
            }
            .onFailure { _pesan.value = "Foto disimpan di HP. Akan diunggah lagi saat internet tersedia." }
    }

    private fun setProfil(profil: ProfilDto, tetapPakaiSalinan: Boolean = false) {
        _profil.value = profil
        profil.nama.takeIf { it.isNotBlank() }?.let { _nama.value = it }
        val dariServer = profil.fotoUrl?.let(::alamatFoto)
        val belumTerunggah = fileBelumTerunggah.exists()
        _foto.value = when {
            // Salinan HP dipakai kalau belum sampai ke server, atau baru saja diunggah dari HP ini.
            fileFoto.exists() && (tetapPakaiSalinan || belumTerunggah) -> fileFoto
            // Selain itu server yang benar (foto bisa saja diganti dari HP lain). Coil menyimpan
            // cache-nya di HP, jadi tetap tampil saat offline.
            else -> dariServer
        }
        if (!tetapPakaiSalinan && !belumTerunggah) fileFoto.delete()
        if (dariServer != null) fileAlamatTerakhir.writeText(dariServer) else fileAlamatTerakhir.delete()
    }

    private suspend fun hapusSalinanFoto() = withContext(Dispatchers.IO) {
        fileFoto.delete()
        fileBelumTerunggah.delete()
        fileAlamatTerakhir.delete()
        _foto.value = null
    }

    /** Baca foto (sudah diputar sesuai EXIF), perkecil ke sisi terpanjang [SISI_MAKS] px, JPEG kualitas 85. */
    private fun perkecil(uri: Uri): ByteArray {
        val asli: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val sisi = maxOf(info.size.width, info.size.height)
                if (sisi > SISI_MAKS) {
                    val skala = SISI_MAKS.toFloat() / sisi
                    decoder.setTargetSize((info.size.width * skala).toInt(), (info.size.height * skala).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                ?: BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri))
        }
        val sisi = maxOf(asli.width, asli.height)
        val kecil = if (sisi > SISI_MAKS) {
            val skala = SISI_MAKS.toFloat() / sisi
            Bitmap.createScaledBitmap(asli, (asli.width * skala).toInt(), (asli.height * skala).toInt(), true)
        } else {
            asli
        }
        return ByteArrayOutputStream().use { out ->
            kecil.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }

    private companion object {
        const val FILE_FOTO = "foto_profil.jpg"
        const val FILE_BELUM_TERUNGGAH = "foto_profil.belum_terunggah"
        const val FILE_ALAMAT_TERAKHIR = "foto_profil.alamat"
        const val SISI_MAKS = 720
    }
}

/** "081234567890" → "0812-3456-7890", supaya enak dibaca di halaman profil. */
fun formatNoHp(noHp: String): String {
    val angka = noHp.filter { it.isDigit() }.let { if (it.startsWith("62")) "0" + it.drop(2) else it }
    return angka.chunked(4).joinToString("-")
}
