package com.sempatapps.presentation.donatur

import com.sempatapps.data.remote.DonasiDto
import com.sempatapps.navigation.BagikanGraph
import androidx.navigation.toRoute
import androidx.lifecycle.SavedStateHandle
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sempatapps.core.util.perkecilFoto
import com.sempatapps.data.location.LokasiPengguna
import com.sempatapps.data.remote.ApiException
import com.sempatapps.data.remote.BuatDonasiRequest
import com.sempatapps.data.remote.LokasiDto
import com.sempatapps.data.remote.SaranPanganDto
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.pesanPengguna
import com.sempatapps.domain.model.Kategori
import com.sempatapps.domain.model.tulisBerat
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlin.math.roundToInt

/** Satuan jumlah pangan dan perkiraan beratnya (gram), dipakai untuk menghitung ringkasan donasi. */
enum class Satuan(val nama: String, val gram: Int) {
    PORSI("porsi", 350),
    POTONG("potong", 80),
    BUNGKUS("bungkus", 250),
    KG("kg", 1000),
}

enum class Dibuat(val teks: String) { BARU("Baru saja"), HARI_INI("Hari ini"), KEMARIN("Kemarin") }

/** Saran AI untuk foto pangan. Hanya saran: tidak pernah menghalangi donatur mengirim. */
sealed interface SaranAi {
    data object Belum : SaranAi
    data object Memeriksa : SaranAi
    data class Ada(val saran: SaranPanganDto) : SaranAi
    data class TidakBisa(val pesan: String) : SaranAi
}

data class IsianDonasi(
    val langkah: Int = 1,
    val foto: ByteArray? = null,
    val saranAi: SaranAi = SaranAi.Belum,
    val nama: String = "",
    val kategori: Kategori? = null,
    val jumlah: String = "",
    val satuan: Satuan = Satuan.PORSI,
    val dibuat: Dibuat? = null,
    val batas: Instant? = null,
    val lokasi: LokasiDto? = null,
    val catatan: String = "",
    val masihLayak: Boolean = false,
    val belumKedaluwarsa: Boolean = false,
    val disimpanBersih: Boolean = false,
    val radiusKm: Int = 5,
    val mengirim: Boolean = false,
    val galat: String? = null,
    /** Terisi setelah berhasil dikirim. */
    val idTerkirim: String? = null,
    /** true = isinya disalin dari donasi lama lewat "Bagikan lagi". */
    val disalin: Boolean = false,
) {
    private val angka: Double? get() = jumlah.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 1000 }
    val beratGram: Int? get() = angka?.let { (it * satuan.gram).roundToInt().coerceIn(1, 1_000_000) }
    val jumlahTertulis: String get() = "$jumlah ${satuan.nama}"
    val perkiraanBerat: String? get() = beratGram?.takeIf { satuan != Satuan.KG }?.let { "Sekitar ${tulisBerat(it.toLong())}" }

    val layak get() = masihLayak && belumKedaluwarsa && disimpanBersih

    /** Isi ulang dari donasi yang dulu. Foto dan waktunya tidak ikut: harus sesuai keadaan sekarang. */
    fun disalinDari(d: DonasiDto): IsianDonasi {
        val satuanLama = Satuan.entries.firstOrNull { d.jumlah.endsWith(" ${it.nama}") }
        return copy(
            disalin = true,
            nama = d.nama,
            kategori = Kategori.dari(d.kategori),
            jumlah = if (satuanLama != null) d.jumlah.removeSuffix(" ${satuanLama.nama}").trim() else "",
            satuan = satuanLama ?: satuan,
            catatan = d.catatan.replace(CATATAN_DIBUAT, ""),
            lokasi = LokasiDto(d.latitude, d.longitude, d.alamatAmbil, d.patokan),
            radiusKm = d.radiusKm,
        )
    }

    /** Yang masih kurang di [langkah] ini, ditulis di bawah tombol supaya jelas kenapa belum bisa lanjut. */
    fun kurang(sekarang: Instant = Instant.now()): String? = when (langkah) {
        1 -> when {
            nama.isBlank() -> "Isi nama pangannya dulu"
            kategori == null -> "Pilih jenis pangannya dulu"
            beratGram == null -> "Isi banyaknya dengan angka"
            else -> null
        }
        2 -> when {
            dibuat == null -> "Pilih kapan pangannya dibuat"
            batas == null -> "Pilih paling lambat diambil"
            batas.isBefore(sekarang.plusSeconds(15 * 60)) -> "Waktu ambilnya terlalu dekat, pilih yang lebih lama"
            lokasi == null -> "Pilih tempat ambil dulu"
            !layak -> "Centang ketiga syarat di atas dulu"
            else -> null
        }
        else -> null
    }
}

/** Kalimat yang ditambahkan sendiri waktu donasi dikirim, lihat [BagikanViewModel.kirim]. */
private val CATATAN_DIBUAT = Regex("^Dibuat (baru saja|hari ini|kemarin)\\.\\s*")

/** Batas ambil dari jam yang dipilih; kalau jamnya sudah lewat hari ini berarti besok. */
internal fun batasDariJam(jam: Int, menit: Int, sekarang: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())): Instant {
    val pilihan = sekarang.with(LocalTime.of(jam, menit))
    return (if (pilihan.isAfter(sekarang)) pilihan else pilihan.plusDays(1)).toInstant()
}

@HiltViewModel
class BagikanViewModel @Inject constructor(
    simpanan: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val repository: SempatRepository,
    private val lokasi: LokasiPengguna,
) : ViewModel() {
    private val _isian = MutableStateFlow(IsianDonasi())
    val isian = _isian.asStateFlow()
    private var pemeriksaan: Job? = null

    init {
        viewModelScope.launch {
            _isian.update { it.copy(radiusKm = lokasi.radiusKm.first().coerceAtLeast(3)) }
            simpanan.toRoute<BagikanGraph>().ulangDari?.let { lama ->
                runCatching { repository.pakai { donasi(it, lama) } }.onSuccess { d -> _isian.update { it.disalinDari(d) } }
            }
            val alamat = runCatching { repository.pakai { profilSaya(it) } }.getOrNull()?.lokasi
            if (alamat != null) _isian.update { if (it.lokasi == null) it.copy(lokasi = alamat) else it }
        }
    }

    fun ubah(ganti: (IsianDonasi) -> IsianDonasi) = _isian.update { ganti(it).copy(galat = null) }

    fun lanjut() = ubah { if (it.kurang() == null && it.langkah < 3) it.copy(langkah = it.langkah + 1) else it }

    /** @return false kalau sudah di langkah pertama, berarti keluar dari formulir. */
    fun mundur(): Boolean {
        if (_isian.value.langkah == 1) return false
        ubah { it.copy(langkah = it.langkah - 1) }
        return true
    }

    fun pilihFoto(uri: Uri) {
        pemeriksaan?.cancel()
        viewModelScope.launch {
            val jpeg = perkecilFoto(context, uri, 1280)
            ubah { it.copy(foto = jpeg ?: it.foto, saranAi = SaranAi.Belum) }
            if (jpeg == null) _isian.update { it.copy(galat = "Foto tidak bisa dibuka. Coba foto lain.") }
        }
    }

    fun hapusFoto() {
        pemeriksaan?.cancel()
        ubah { it.copy(foto = null, saranAi = SaranAi.Belum) }
    }

    fun mintaSaranAi() {
        val isi = _isian.value
        val foto = isi.foto ?: return
        pemeriksaan?.cancel()
        ubah { it.copy(saranAi = SaranAi.Memeriksa) }
        pemeriksaan = viewModelScope.launch {
            val hasil = try {
                SaranAi.Ada(repository.pakai { cekPangan(it, foto, isi.nama, isi.kategori?.nama.orEmpty()) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                SaranAi.TidakBisa(if (e.kode == 503) "AI sedang tidak tersedia. Kamu tetap bisa lanjut tanpa AI." else e.pesanPengguna())
            } catch (e: Exception) {
                SaranAi.TidakBisa(e.pesanPengguna())
            }
            _isian.update { it.copy(saranAi = hasil) }
        }
    }

    fun pilihBatas(batas: Instant) = ubah { it.copy(batas = batas) }

    fun pilihLama(jam: Long) = ubah { it.copy(batas = Instant.now().plus(Duration.ofHours(jam))) }

    fun kirim() {
        val isi = _isian.value
        val kategori = isi.kategori ?: return
        val berat = isi.beratGram ?: return
        val batas = isi.batas ?: return
        if (isi.mengirim || isi.idTerkirim != null) return
        _isian.update { it.copy(mengirim = true, galat = null) }
        viewModelScope.launch {
            try {
                val hasil = repository.pakai { token ->
                    val url = isi.foto?.let { unggahFoto(token, it) }
                    buatDonasi(
                        token,
                        BuatDonasiRequest(
                            nama = isi.nama.trim(),
                            kategori = kategori.nama,
                            jumlah = isi.jumlahTertulis,
                            beratGram = berat,
                            batasAmbil = batas.toString(),
                            catatan = listOfNotNull(isi.dibuat?.let { "Dibuat ${it.teks.lowercase()}." }, isi.catatan.trim().ifBlank { null }).joinToString(" "),
                            fotoUrl = url,
                            lokasi = isi.lokasi,
                            radiusKm = isi.radiusKm,
                        ),
                    )
                }
                _isian.update { it.copy(idTerkirim = hasil.id) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isian.update { it.copy(galat = e.pesanPengguna()) }
            } finally {
                _isian.update { it.copy(mengirim = false) }
            }
        }
    }
}
