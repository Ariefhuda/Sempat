package com.sempatapps.presentation.umum

import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.sempatapps.domain.model.namaValid
import com.sempatapps.core.util.UkuranTulisan
import com.sempatapps.BuildConfig
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.core.designsystem.component.PilihanPil
import com.sempatapps.core.designsystem.component.IsianDialog
import com.sempatapps.core.designsystem.component.PesanDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sempatapps.R
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.GarisKartu
import com.sempatapps.core.designsystem.Heading2
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.AvatarProfil
import com.sempatapps.core.designsystem.component.BarisInfo
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.designsystem.component.TombolBahaya
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.domain.model.formatNoHp
import com.sempatapps.presentation.akun.AkunViewModel

@Composable
fun ProfilScreen(
    peran: HomeRole,
    akun: AkunViewModel,
    /** Donatur: "12,5 kg dari 8 kali berbagi". */
    ringkasan: String?,
    onUbahAlamat: () -> Unit,
    onChat: () -> Unit,
    onPertanyaan: () -> Unit,
    onKebutuhan: () -> Unit,
    onGantiPassword: () -> Unit,
    onHubungi: () -> Unit,
    onAturan: () -> Unit,
    onHapusAkun: () -> Unit,
    onKeluar: () -> Unit,
) {
    val context = LocalContext.current
    val nama by akun.nama.collectAsStateWithLifecycle()
    val profil by akun.profil.collectAsStateWithLifecycle()
    val foto by akun.foto.collectAsStateWithLifecycle()
    val sibuk by akun.sedangProses.collectAsStateWithLifecycle()
    val pesan by akun.pesan.collectAsStateWithLifecycle()
    var tanyaKeluar by rememberSaveable { mutableStateOf(false) }

    var ubahNama by rememberSaveable { mutableStateOf(false) }

    LayarSempat("Profil", onKembali = null) {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AvatarProfil(
                    foto = foto,
                    bawaan = if (peran == HomeRole.DONOR) R.drawable.avatar_donatur else R.drawable.avatar_penerima,
                    sedangProses = sibuk,
                    onPilihFoto = akun::gantiFoto,
                    onHapusFoto = akun::hapusFoto,
                )
                Text(nama, style = Heading2, textAlign = TextAlign.Center)
                LabelStatus(if (peran == HomeRole.DONOR) "Donatur" else "Penerima")
                TautanTeks("Ganti nama", { ubahNama = true })
                if (foto == null) {
                    Text("Tekan gambar di atas untuk memasang fotomu. Orang lebih percaya kalau ada wajahnya.", style = Caption, textAlign = TextAlign.Center)
                }
            }
        }
        item {
            Kartu {
                Text("Alamat", style = Title)
                BarisInfo(
                    Icons.Outlined.Place,
                    profil?.lokasi?.alamat?.ifBlank { null } ?: "Belum diisi",
                    keterangan = profil?.lokasi?.patokan?.ifBlank { null }
                        ?: if (peran == HomeRole.DONOR) "Tempat ambil yang biasa dipakai" else "Dipakai kalau lokasi HP mati",
                    tautan = "Ubah",
                    onTautan = onUbahAlamat,
                )
            }
        }
        item {
            Kartu {
                Text("Data akun", style = Title)
                BarisInfo(Icons.Outlined.Phone, profil?.noHp?.let(::formatNoHp) ?: "-", keterangan = "Nomor untuk masuk")
                HorizontalDivider(color = GarisKartu)
                val ktp = !profil?.nik.isNullOrBlank()
                BarisInfo(
                    Icons.Outlined.Badge,
                    if (ktp) "Data KTP terisi" else "Tanpa KTP",
                    keterangan = if (ktp) "NIK ${profil?.nik}" else "Tidak masalah, semua fitur tetap bisa dipakai",
                )
                if (ringkasan != null) {
                    HorizontalDivider(color = GarisKartu)
                    BarisInfo(Icons.Outlined.VolunteerActivism, ringkasan, keterangan = "Sudah sampai ke penerima")
                }
            }
        }
        item {
            Kartu {
                Text("Ukuran tulisan", style = Title)
                val ukuran = UkuranTulisan.ambil(context)
                UkuranTulisan.entries.forEach { u ->
                    PilihanPil(u.nama, u == ukuran, { UkuranTulisan.ganti(context, u) }, Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Kartu {
                if (peran == HomeRole.RECIPIENT) {
                    BarisInfo(Icons.Outlined.EditNote, "Kebutuhanku", keterangan = "Dilihat donatur di sekitarmu", tautan = "Buka", onTautan = onKebutuhan)
                    HorizontalDivider(color = GarisKartu)
                }
                BarisInfo(Icons.AutoMirrored.Outlined.Chat, "Chat", tautan = "Buka", onTautan = onChat)
                HorizontalDivider(color = GarisKartu)
                BarisInfo(Icons.AutoMirrored.Outlined.HelpOutline, "Pertanyaan umum", tautan = "Buka", onTautan = onPertanyaan)
                HorizontalDivider(color = GarisKartu)
                BarisInfo(Icons.Outlined.SupportAgent, "Hubungi kami", keterangan = "Ada masalah atau bingung", tautan = "Buka", onTautan = onHubungi)
                HorizontalDivider(color = GarisKartu)
                BarisInfo(Icons.Outlined.Shield, "Aturan dan privasi", tautan = "Buka", onTautan = onAturan)
                HorizontalDivider(color = GarisKartu)
                BarisInfo(Icons.Outlined.Lock, "Password", tautan = "Ganti", onTautan = onGantiPassword)
            }
        }
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SecondaryButton("Keluar dari akun", { tanyaKeluar = true })
                Spacer(Modifier.height(8.dp))
                TombolBahaya("Hapus akun", onHapusAkun)
                Text("SemPat versi ${BuildConfig.VERSION_NAME}", style = Caption)
            }
        }
    }

    pesan?.let { PesanDialog(it, akun::pesanDitampilkan, judul = "Info") }
    if (ubahNama) {
        IsianDialog(
            judul = "Ganti nama",
            penjelasan = "Nama ini yang dilihat orang lain di SemPat.",
            awal = nama,
            contoh = "Nama atau nama usahamu",
            tombol = "Simpan nama",
            kapital = KeyboardCapitalization.Words,
            periksa = { if (namaValid(it)) null else "Isi minimal dua huruf" },
            onSimpan = {
                ubahNama = false
                if (it != nama) akun.ubahNama(it)
            },
            onTutup = { ubahNama = false },
        )
    }

    if (tanyaKeluar) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_keluar_akun,
            title = "Keluar dari akun?",
            message = "Untuk masuk lagi kamu perlu password, atau kode yang dikirim ke WhatsApp-mu.",
            secondaryText = "Tidak jadi",
            primaryText = "Ya, keluar",
            onPrimary = {
                tanyaKeluar = false
                akun.keluar(onKeluar)
            },
            onDismiss = { tanyaKeluar = false },
        )
    }
}
