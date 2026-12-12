package com.sempatapps.server.sekitar

import java.util.UUID
import kotlin.math.floor

/**
 * Menyamarkan lokasi orang sampai permintaannya disetujui.
 *
 * Titik dibulatkan ke kotak ±220 m lalu digeser di dalam kotak itu (supaya orang yang berdekatan
 * tidak bertumpuk di peta). Geserannya dihitung dari id, bukan dari titik asli, jadi titik asli
 * tidak bisa dihitung balik. Jarak yang ditampilkan juga dihitung dari titik samaran ini;
 * kalau dari titik asli, orang bisa mencari rumah seseorang dengan mengukur jarak dari tiga tempat.
 */
fun titikSamar(id: UUID, lat: Double, lng: Double): Pair<Double, Double> {
    fun samar(nilai: Double, bit: Long): Double {
        val geser = ((bit and 0xFF).toDouble() / 255.0) * 0.8 + 0.1
        return (floor(nilai / KOTAK) + geser) * KOTAK
    }
    return samar(lat, id.leastSignificantBits) to samar(lng, id.leastSignificantBits shr 8)
}

/** "Jl. Dr. Mansyur No. 9, Padang Bulan, Medan Baru" → "Padang Bulan, Medan Baru". */
fun wilayahDari(alamat: String, kota: String): String {
    val bagian = alamat.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    return bagian.drop(1).take(2).joinToString(", ").ifEmpty { kota.rapikanNama() }
}

/** Nama dari KTP huruf besar semua: "SITI RAHMA" → "Siti Rahma". Nama yang diketik sendiri tidak diubah. */
fun String.rapikanNama(): String =
    if (this == uppercase()) lowercase().split(" ").joinToString(" ") { it.replaceFirstChar(Char::uppercase) } else this

private const val KOTAK = 0.002
