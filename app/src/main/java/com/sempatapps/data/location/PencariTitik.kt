package com.sempatapps.data.location

import com.sempatapps.data.repository.SempatRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** Titik yang dipakai untuk mencari "yang terdekat". */
data class TitikCari(
    val titik: Koordinat?,
    /** Nama tempatnya, mis. "Padang Bulan, Kota Medan". */
    val nama: String,
    /** true = posisi HP sekarang; false = alamat yang disimpan di akun. */
    val dariGps: Boolean,
)

/**
 * Menentukan "dekat dari mana": posisi HP sekarang kalau diizinkan, kalau tidak alamat di akun.
 * Beranda, Cari, dan Sekitar memakai titik yang sama supaya jaraknya tidak berbeda-beda.
 */
@Singleton
class PencariTitik @Inject constructor(
    private val lokasi: LokasiPengguna,
    private val repository: SempatRepository,
    private val geocoder: AlamatGeocoder,
) {
    private val _terakhir = MutableStateFlow<TitikCari?>(null)
    val terakhir = _terakhir.asStateFlow()

    private val _diganti = MutableStateFlow(0)

    /** Naik tiap kali orangnya mengganti "cari dari mana", tanda untuk Beranda memuat ulang. */
    val diganti = _diganti.asStateFlow()

    suspend fun perbarui(): TitikCari {
        val gps = if (lokasi.pakaiGps.first()) lokasi.sekarang() else null
        val hasil = if (gps != null) {
            val lama = _terakhir.value
            // Nama tempat tidak berubah kalau baru bergeser sedikit, jadi tidak perlu ditanyakan lagi.
            val nama = if (lama != null && lama.dariGps && lama.titik != null && jarakMeter(lama.titik, gps) < 250) {
                lama.nama
            } else {
                geocoder.alamatDari(gps.latitude, gps.longitude)?.teks?.let(::wilayahSaja) ?: "Lokasimu sekarang"
            }
            TitikCari(gps, nama, dariGps = true)
        } else {
            val akun = repository.pakai { profilSaya(it) }.lokasi
            TitikCari(
                titik = akun?.let { Koordinat(it.latitude, it.longitude) },
                nama = akun?.alamat?.ifBlank { null } ?: "Alamat belum diisi",
                dariGps = false,
            )
        }
        _terakhir.value = hasil
        return hasil
    }

    /** Dipakai layar peta yang menerima posisi terus-menerus. */
    fun catatPosisi(titik: Koordinat) {
        val lama = _terakhir.value ?: return
        if (lama.dariGps) _terakhir.value = lama.copy(titik = titik)
    }

    fun lupakan() {
        _terakhir.value = null
        _diganti.value++
    }
}

/** "Jalan X No. 5, Padang Bulan, Medan Baru, Kota Medan" → "Padang Bulan, Medan Baru". */
internal fun wilayahSaja(alamat: String): String {
    val bagian = alamat.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    return if (bagian.size <= 2) bagian.joinToString(", ") else bagian.drop(1).take(2).joinToString(", ")
}

/** Jarak lurus antara dua titik, dalam meter. */
fun jarakMeter(a: Koordinat, b: Koordinat): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(b.latitude - a.latitude)
    val dLng = Math.toRadians(b.longitude - a.longitude)
    val h = Math.sin(dLat / 2).let { it * it } +
        Math.cos(Math.toRadians(a.latitude)) * Math.cos(Math.toRadians(b.latitude)) * Math.sin(dLng / 2).let { it * it }
    return 2 * r * Math.asin(Math.sqrt(h))
}
