package com.sempatapps.domain.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// Mengubah data server jadi kalimat yang enak dibaca. Semua layar memakai fungsi di sini,
// jadi jam, jarak, dan berat selalu ditulis dengan cara yang sama.

private val BAHASA = Locale("id", "ID")
private val JAM = DateTimeFormatter.ofPattern("HH.mm", BAHASA)
private val TANGGAL = DateTimeFormatter.ofPattern("EEEE, d MMM", BAHASA)

fun waktuServer(iso: String): Instant? = runCatching { Instant.parse(iso) }.getOrNull()

/** "hari ini 19.00", "besok 08.00", "Senin, 15 Des 08.00". */
fun tulisWaktu(waktu: Instant, sekarang: Instant = Instant.now(), zona: ZoneId = ZoneId.systemDefault()): String {
    val lokal = waktu.atZone(zona)
    val jam = JAM.format(lokal)
    return when (lokal.toLocalDate()) {
        sekarang.atZone(zona).toLocalDate() -> "hari ini $jam"
        sekarang.atZone(zona).toLocalDate().plusDays(1) -> "besok $jam"
        sekarang.atZone(zona).toLocalDate().minusDays(1) -> "kemarin $jam"
        else -> "${TANGGAL.format(lokal)} $jam"
    }
}

fun tulisWaktu(iso: String): String = waktuServer(iso)?.let { tulisWaktu(it) } ?: "-"

/** "Baru saja", "4 menit lalu", "2 jam lalu", lalu "kemarin 17.10". */
fun berapaLama(iso: String, sekarang: Instant = Instant.now()): String {
    val waktu = waktuServer(iso) ?: return ""
    val menit = Duration.between(waktu, sekarang).toMinutes()
    return when {
        menit < 1 -> "Baru saja"
        menit < 60 -> "$menit menit lalu"
        menit < 60 * 12 -> "${menit / 60} jam lalu"
        else -> tulisWaktu(waktu, sekarang).replaceFirstChar { it.uppercase() }
    }
}

/** "09.41" untuk gelembung chat. */
fun jam(iso: String): String = waktuServer(iso)?.let { JAM.format(it.atZone(ZoneId.systemDefault())) } ?: ""

/** Sisa waktu yang mendesak, mis. "45 menit lagi". null = masih lama (lebih dari 2 jam). */
fun sisaWaktuMendesak(batasIso: String, sekarang: Instant = Instant.now()): String? {
    val batas = waktuServer(batasIso) ?: return null
    val menit = Duration.between(sekarang, batas).toMinutes()
    return when {
        menit <= 0 -> "Waktunya habis"
        menit < 60 -> "$menit menit lagi"
        menit <= 120 -> "${menit / 60} jam lagi"
        else -> null
    }
}

/** Judul kelompok notifikasi. */
fun kelompokHari(iso: String, hariIni: LocalDate = LocalDate.now()): String {
    val tanggal = waktuServer(iso)?.atZone(ZoneId.systemDefault())?.toLocalDate() ?: return "Sebelumnya"
    return when (tanggal) {
        hariIni -> "Hari ini"
        hariIni.minusDays(1) -> "Kemarin"
        else -> "Sebelumnya"
    }
}

/** "800 m", "1,5 km", "12 km". */
fun tulisJarak(km: Double): String = when {
    km < 0.05 -> "50 m"
    km < 1 -> "${(km * 20).roundToInt() * 50} m".let { if (it == "1000 m") "1 km" else it }
    km < 10 -> String.format(BAHASA, "%.1f km", km).replace(",0 km", " km")
    else -> "${km.roundToInt()} km"
}

/** "750 gram", "1,5 kg". */
fun tulisBerat(gram: Long): String = when {
    gram < 1000 -> "$gram gram"
    gram < 100_000 -> String.format(BAHASA, "%.1f kg", gram / 1000.0).replace(",0 kg", " kg")
    else -> "${gram / 1000} kg"
}

/** "081234567890" → "0812-3456-7890", supaya enak dibaca dan didiktekan. */
fun formatNoHp(noHp: String): String {
    // Nomor bisa datang sebagai 62812…, 0812…, atau 812… (isian tanpa +62).
    val angka = "0" + noHp.filter { it.isDigit() }.removePrefix("62").removePrefix("0")
    return angka.chunked(4).joinToString("-")
}

/** Nama panggilan untuk sapaan: "MUHAMMAD ARIEF HUDA" → "Muhammad Arief". */
fun namaPanggilan(nama: String): String {
    val rapi = nama.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .map { if (it.length > 2 && it == it.uppercase()) it.lowercase().replaceFirstChar(Char::uppercase) else it }
    // Nama pendek atau nama usaha ("Dapur Bu Ratna") ditulis utuh; nama panjang cukup dua kata.
    val utuh = rapi.joinToString(" ")
    return if (utuh.length <= 18) utuh else rapi.take(2).joinToString(" ")
}

/** "Siti Aminah" → "SA", dipakai kalau orangnya belum punya foto. */
fun inisial(nama: String): String =
    nama.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }


/**
 * Pilihan "kapan kamu ambil" yang masih masuk akal: belum lewat, dan mulai sebelum [batas].
 * Jam 8 malam tidak ada lagi "Siang ini".
 */
fun pilihanKapan(batas: Instant, sekarang: Instant = Instant.now(), zona: ZoneId = ZoneId.systemDefault()): List<String> {
    val hariIni = sekarang.atZone(zona).toLocalDate()
    // Nama, hari ke-, jam mulai, jam selesai.
    val bagian = listOf(
        Bagian("Pagi ini", 0, 6, 11), Bagian("Siang ini", 0, 11, 15), Bagian("Sore ini", 0, 15, 18), Bagian("Malam ini", 0, 18, 22),
        Bagian("Besok pagi", 1, 6, 11), Bagian("Besok siang", 1, 11, 15), Bagian("Besok sore", 1, 15, 18), Bagian("Besok malam", 1, 18, 22),
    )
    return listOf("Secepatnya") + bagian.filter { b ->
        val mulai = hariIni.plusDays(b.hari).atTime(b.mulai, 0).atZone(zona).toInstant()
        val selesai = hariIni.plusDays(b.hari).atTime(b.selesai, 0).atZone(zona).toInstant()
        mulai.isBefore(batas) && selesai.isAfter(sekarang.plusSeconds(30 * 60))
    }.map { it.nama }.take(5)
}

private class Bagian(val nama: String, val hari: Long, val mulai: Int, val selesai: Int)
