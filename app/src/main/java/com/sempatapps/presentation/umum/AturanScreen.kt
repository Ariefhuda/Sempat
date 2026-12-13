package com.sempatapps.presentation.umum

import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.JudulBagian
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.LayarSempat

private val ATURAN = listOf(
    "Semua gratis" to "Pangan di SemPat tidak boleh dijual. Jangan meminta atau mengirim uang.",
    "Bagikan yang layak" to "Hanya pangan yang tidak basi, tidak berjamur, dan belum kedaluwarsa. Kalau kamu sendiri ragu memakannya, jangan dibagikan.",
    "Periksa sebelum makan" to "SemPat tidak memeriksa pangannya satu per satu. Cium baunya dan lihat kondisinya waktu mengambil. Kalau ragu, jangan dimakan.",
    "Tepati janji" to "Kalau tidak jadi mengambil, batalkan secepatnya supaya orang lain bisa memintanya.",
    "Saling menghormati" to "Pangan atau orang yang melanggar bisa dilaporkan. Pangan yang dilaporkan lebih dari 5 orang disembunyikan dulu sampai diperiksa, dan akun yang melanggar bisa dihentikan.",
)

private val PRIVASI = listOf(
    "Yang kami simpan" to "Nama, nomor HP, alamat dan titiknya di peta, foto yang kamu pasang, pangan dan permintaanmu, serta isi chat. Kalau kamu mengisi data KTP: kota, tanggal lahir, dan NIK yang diacak. Yang masih terbaca hanya delapan angkanya.",
    "Yang tidak kami simpan" to "Foto KTP. Fotonya dibaca di HP-mu dan tidak dikirim. Posisi HP-mu dipakai untuk mencari yang terdekat, tidak dicatat.",
    "Siapa yang bisa melihat" to "Orang lain hanya melihat nama, foto, dan daerahmu. Alamat lengkap donatur dan nomor HP baru terlihat oleh orang yang permintaannya sudah disetujui. Pengelola bisa melihat pangan dan laporan.",
    "Layanan lain yang dipakai" to "Kode masuk dikirim lewat WhatsApp. Pemberitahuan dikirim lewat Google. Kalau kamu meminta saran AI, foto pangannya dikirim ke AI milik Google.",
    "Menghapus datamu" to "Buka Profil, lalu “Hapus akun”. Nama, nomor HP, alamat, dan fotomu langsung dihapus.",
)

/** Aturan main dan privasi dengan bahasa sehari-hari. Dibuka dari Profil dan dari persetujuan waktu daftar. */
@Composable
fun AturanScreen(onKembali: () -> Unit) {
    LayarSempat("Aturan dan privasi", onKembali) {
        item { JudulBagian("Aturan memakai SemPat") }
        items(ATURAN) { (judul, isi) -> Butir(judul, isi) }
        item { JudulBagian("Datamu") }
        items(PRIVASI) { (judul, isi) -> Butir(judul, isi) }
    }
}

@Composable
private fun Butir(judul: String, isi: String) {
    Kartu {
        Text(judul, style = Title)
        Text(isi, style = Body)
    }
}
