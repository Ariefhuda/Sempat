package com.sempatapps.domain.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

// Aturan isian form daftar. Server juga mengecek hal yang sama (server/.../auth/Validasi.kt).

/** Nomor HP Indonesia: boleh diawali 0, 62, atau langsung 8. Contoh: 081234567890. */
fun noHpValid(noHp: String): Boolean {
    val angka = noHp.filter(Char::isDigit).removePrefix("62").removePrefix("0")
    return angka.startsWith("8") && angka.length in 9..12
}

/**
 * Rapikan nomor yang diketik atau ditempel: "+62 812-3456-7890" dan "0812 3456 7890" jadi "81234567890".
 * Awalan +62 sudah tertulis di kolomnya, jadi 0 dan 62 di depan dibuang.
 */
fun rapikanNoHp(teks: String): String =
    teks.filter { it in '0'..'9' }.removePrefix("62").trimStart('0').take(12)

/**
 * Apa yang salah dari nomor yang sudah dirapikan, atau null kalau belum ada yang perlu ditegur.
 * [selesai] = orangnya sudah pindah kolom atau menekan tombol; sebelum itu nomor yang belum lengkap dibiarkan.
 */
fun pesanNoHp(noHp: String, selesai: Boolean): String? = when {
    noHp.isEmpty() -> if (selesai) "Isi nomor HP dulu" else null
    !noHp.startsWith("8") -> "Nomor HP dimulai dengan 08 atau 8, contoh: 812 3456 7890"
    selesai && !noHpValid(noHp) -> "Nomornya masih kurang, coba cek lagi"
    else -> null
}

/** Nama orang atau usaha: paling sedikit dua huruf, jadi "-" atau "123" tidak lolos. */
fun namaValid(nama: String): Boolean = nama.count(Char::isLetter) >= 2

/** "12051998" atau "12/05/1998" → "12-05-1998". Garisnya ditulis sendiri, orang cukup mengetik angka. */
fun rapikanTanggal(teks: String): String {
    val angka = teks.filter { it in '0'..'9' }.take(8)
    return listOf(angka.take(2), angka.drop(2).take(2), angka.drop(4)).filter { it.isNotEmpty() }.joinToString("-")
}

/** Penjelasan untuk kolom KTP yang belum benar (lihat [kolomKtpSalah]). */
fun pesanKtp(field: KtpField, ktp: KtpData): String = when (field) {
    KtpField.NIK -> if (ktp.nik.isEmpty()) "Isi 16 angka NIK" else "NIK itu 16 angka, kurang ${16 - ktp.nik.length} lagi"
    KtpField.NAMA -> "Isi nama sesuai KTP"
    KtpField.TANGGAL_LAHIR -> "Tanggal, bulan, tahun. Contoh: 12-05-1998"
    KtpField.KABUPATEN_KOTA -> "Isi kota atau kabupatenmu"
    KtpField.ALAMAT -> "Cek lagi alamatnya"
}

/**
 * Kolom yang isinya belum benar. Kosong = boleh lanjut.
 *
 * KTP tidak wajib. Dengan [tanpaKtp] yang diperlukan hanya nama; NIK dan tanggal lahir dibiarkan kosong.
 */
fun kolomKtpSalah(ktp: KtpData, hariIni: LocalDate = LocalDate.now(), tanpaKtp: Boolean = false): Set<KtpField> = buildSet {
    if (!namaValid(ktp.nama)) add(KtpField.NAMA)
    if (tanpaKtp) return@buildSet
    if (ktp.nik.length != 16 || !ktp.nik.all(Char::isDigit)) add(KtpField.NIK)
    if (!tanggalLahirValid(ktp.tanggalLahir, hariIni)) add(KtpField.TANGGAL_LAHIR)
    if (ktp.kabupatenKota.isBlank()) add(KtpField.KABUPATEN_KOTA)
}

private val FORMAT_TANGGAL: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT)

private fun tanggalLahirValid(tanggal: String, hariIni: LocalDate): Boolean = try {
    LocalDate.parse(tanggal, FORMAT_TANGGAL).isBefore(hariIni)
} catch (_: DateTimeParseException) {
    false
}
