package com.sempatapps.presentation.umum

import com.sempatapps.core.designsystem.component.SecondaryButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.Muted
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.JudulBagian
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.domain.model.HomeRole

private data class Tanya(val pertanyaan: String, val jawaban: String)

private val UNTUK_PENERIMA = listOf(
    Tanya("Bagaimana cara mendapat pangan?", "Buka tab Cari, pilih pangan yang dekat, lalu tekan “Minta pangan ini”. Tunggu donatur menyetujui. Setelah disetujui, alamatnya muncul dan kamu bisa mengambilnya."),
    Tanya("Apakah harus bayar?", "Tidak. Semua pangan di SemPat gratis. Kalau ada yang meminta uang, jangan dibayar."),
    Tanya("Apakah pangannya diantar?", "Tidak. Pangan diambil sendiri di tempat donatur sebelum batas waktunya."),
    Tanya("Belum ada pangan yang cocok?", "Di Beranda, tekan “Tulis kebutuhan”. Donatur di sekitarmu bisa melihatnya, dan kamu diberi tahu kalau ada pangan baru di dekatmu."),
    Tanya("Tidak jadi mengambil?", "Buka tab Bantuan, pilih pangannya, lalu tekan “Batalkan permintaan”. Batalkan secepatnya supaya orang lain bisa mengambilnya."),
    Tanya("Boleh minta berapa banyak?", "Paling banyak 5 permintaan berjalan dalam satu waktu, supaya semua kebagian."),
    Tanya("Kenapa alamat donatur belum terlihat?", "Untuk keamanan. Alamat lengkap dan nomor HP baru muncul setelah permintaanmu disetujui."),
)

private val UNTUK_DONATUR = listOf(
    Tanya("Bagaimana cara membagikan pangan?", "Tekan “Bagikan pangan” di Beranda. Isi nama dan jumlahnya, tentukan sampai jam berapa bisa diambil, lalu kirim. Penerima di sekitarmu akan diberi tahu."),
    Tanya("Siapa yang menentukan penerimanya?", "Kamu. Setiap permintaan masuk ke halaman pangan itu, lalu kamu pilih mau menyetujui yang mana."),
    Tanya("Pangan seperti apa yang boleh dibagikan?", "Yang masih layak dimakan: tidak basi, tidak berjamur, belum kedaluwarsa, dan disimpan bersih. Kalau kamu sendiri ragu memakannya, jangan dibagikan."),
    Tanya("Orangnya tidak datang mengambil?", "Buka pangannya, lalu “Buka pengambilan”. Coba telepon dulu. Kalau memang tidak datang, tekan “Orangnya tidak datang” supaya pangannya bisa diminta orang lain."),
    Tanya("Pangannya sudah diambil, tapi masih “Akan diambil”?", "Buka pengambilannya, lalu tekan “Sudah diambil”."),
    Tanya("Waktu ambilnya terlalu cepat habis?", "Buka pangannya, lalu tekan “Ubah” di sebelah waktu ambil."),
    Tanya("Sering membagikan pangan yang sama?", "Buka pangan yang lama di Riwayat, lalu tekan “Bagikan lagi”. Isinya sudah tersalin."),
    Tanya("Apa gunanya saran AI?", "AI melihat fotomu dan memberi tahu kalau ada yang tampak rusak. Itu hanya saran. AI tidak bisa mencium bau atau tahu rasa, jadi keputusannya tetap di kamu."),
    Tanya("Siapa yang bisa melihat alamatku?", "Hanya penerima yang permintaannya kamu setujui. Orang lain hanya melihat nama daerahnya."),
)

private val UNTUK_SEMUA = listOf(
    Tanya("Apakah harus punya KTP?", "Tidak wajib. KTP hanya membantu mengisi data lebih cepat. Fotonya dibaca di HP-mu dan tidak dikirim ke mana pun."),
    Tanya("Bagaimana cara menghubungi orangnya?", "Setelah permintaan disetujui, ada tombol Chat dan Telepon di halaman pengambilan."),
    Tanya("Bagaimana mengganti foto, nama, atau alamat?", "Buka tab Profil. Tekan fotomu, “Ganti nama”, atau “Ubah” di bagian alamat."),
    Tanya("Tulisannya terlalu kecil?", "Buka tab Profil, lalu pilih Besar atau Sangat besar di bagian “Ukuran tulisan”."),
    Tanya("Lupa password?", "Di halaman Masuk, tekan “Masuk pakai kode WhatsApp”. Setelah masuk, ganti passwordnya di Profil."),
    Tanya("Ada pangan atau orang yang aneh?", "Tekan “Laporkan” di halaman pangan, pengambilan, atau chat. Orangnya tidak tahu siapa yang melapor."),
    Tanya("Kenapa peta tidak menunjukkan tempatku?", "Nyalakan Lokasi di HP dan izinkan SemPat memakainya. Lalu tekan tombol “Lokasiku” di peta."),
)

/** Pertanyaan yang paling sering muncul. Tekan pertanyaannya, jawabannya terbuka di bawahnya. */
@Composable
fun PertanyaanUmumScreen(peran: HomeRole, onKembali: () -> Unit, onHubungi: () -> Unit) {
    var terbuka by rememberSaveable { mutableStateOf<String?>(null) }
    LayarSempat("Pertanyaan umum", onKembali) {
        item { Text("Tekan pertanyaannya untuk melihat jawaban.", style = Body, color = Muted) }
        val kelompok = listOf((if (peran == HomeRole.DONOR) "Berbagi pangan" else "Mendapat pangan") to (if (peran == HomeRole.DONOR) UNTUK_DONATUR else UNTUK_PENERIMA), "Akun dan keamanan" to UNTUK_SEMUA)
        kelompok.forEach { (judul, daftar) ->
            item(key = judul) { JudulBagian(judul) }
            items(daftar, key = { it.pertanyaan }) { t ->
                val buka = terbuka == t.pertanyaan
                val putar by animateFloatAsState(if (buka) 180f else 0f, label = "panah")
                Kartu(
                    onClick = { terbuka = if (buka) null else t.pertanyaan },
                    modifier = Modifier.semantics { stateDescription = if (buka) "Terbuka" else "Tertutup" },
                ) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.pertanyaan, style = Title, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = PrimaryDark, modifier = Modifier.rotate(putar))
                    }
                    AnimatedVisibility(buka) { Text(t.jawaban, style = Body) }
                }
            }
        }
        item { SecondaryButton("Belum terjawab? Hubungi kami", onHubungi) }
    }
}
