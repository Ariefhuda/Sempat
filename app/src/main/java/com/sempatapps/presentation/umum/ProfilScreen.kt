package com.sempatapps.presentation.umum

import android.widget.Toast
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
import androidx.compose.runtime.LaunchedEffect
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
    onKeluar: () -> Unit,
) {
    val context = LocalContext.current
    val nama by akun.nama.collectAsStateWithLifecycle()
    val profil by akun.profil.collectAsStateWithLifecycle()
    val foto by akun.foto.collectAsStateWithLifecycle()
    val sibuk by akun.sedangProses.collectAsStateWithLifecycle()
    val pesan by akun.pesan.collectAsStateWithLifecycle()
    var tanyaKeluar by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(pesan) {
        pesan?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            akun.pesanDitampilkan()
        }
    }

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
                if (peran == HomeRole.RECIPIENT) {
                    BarisInfo(Icons.Outlined.EditNote, "Kebutuhanku", keterangan = "Dilihat donatur di sekitarmu", tautan = "Buka", onTautan = onKebutuhan)
                    HorizontalDivider(color = GarisKartu)
                }
                BarisInfo(Icons.AutoMirrored.Outlined.Chat, "Chat", tautan = "Buka", onTautan = onChat)
                HorizontalDivider(color = GarisKartu)
                BarisInfo(Icons.AutoMirrored.Outlined.HelpOutline, "Pertanyaan umum", tautan = "Buka", onTautan = onPertanyaan)
            }
        }
        item { TombolBahaya("Keluar dari akun", { tanyaKeluar = true }) }
    }

    if (tanyaKeluar) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_keluar_akun,
            title = "Keluar dari akun?",
            message = "Kamu perlu nomor HP dan password untuk masuk lagi.",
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
