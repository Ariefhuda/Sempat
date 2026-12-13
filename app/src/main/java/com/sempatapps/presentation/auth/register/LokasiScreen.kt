package com.sempatapps.presentation.auth.register

import com.sempatapps.core.designsystem.component.TautanTeks
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.component.BarisCentang
import com.sempatapps.core.designsystem.component.BarisInfo
import com.sempatapps.core.designsystem.component.ErrorBox
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.Peta3D
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.core.designsystem.component.SempatTextField
import com.sempatapps.core.designsystem.component.rememberKendaliPeta
import com.sempatapps.core.util.bukaPengaturanLokasi
import com.sempatapps.core.util.rememberMintaLokasi
import com.sempatapps.data.location.Koordinat
import com.sempatapps.domain.model.HomeRole

/**
 * Langkah lokasi saat daftar. Tiga cara mengisinya: posisi HP sekarang, alamat di KTP (kalau difoto),
 * atau memilih sendiri di peta. Semuanya bisa diganti lagi nanti di Profil.
 */
@Composable
fun LokasiScreen(
    viewModel: RegisterViewModel,
    onBackClick: () -> Unit,
    onPilihDiPeta: () -> Unit,
    onKodeTerkirim: () -> Unit,
    onMasuk: () -> Unit,
    onAturan: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val donatur = state.data.peran == HomeRole.DONOR
    val lokasi = state.data.lokasi
    val minta = rememberMintaLokasi { boleh -> viewModel.pakaiLokasiSekarang(boleh) }
    LaunchedEffect(Unit) { viewModel.hapusError() }

    LayarSempat(
        judul = "Lokasi",
        onKembali = onBackClick,
        bawah = {
            PrimaryButton(
                text = if (state.sedangProses) "Mengirim kode…" else "Buat akun",
                onClick = { viewModel.buatAkun(onKodeTerkirim) },
                enabled = lokasi != null && state.setujuKetentuan && !state.sedangProses,
            )
            when {
                lokasi == null -> Text("Isi lokasimu dulu", style = Caption)
                !state.setujuKetentuan -> Text("Centang persetujuan di atas dulu", style = Caption)
            }
        },
    ) {
        item { LangkahDaftar(3) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (donatur) "Di mana pangan bisa diambil?" else "Di mana kamu berada?", style = Heading3)
                Text(
                    if (donatur) "Alamat lengkap hanya terlihat oleh penerima yang kamu setujui." else "Dipakai untuk mencari pangan terdekat. Orang lain hanya melihat nama daerahmu.",
                    style = Body,
                )
            }
        }
        if (lokasi != null) {
            item {
                val titik = Koordinat(lokasi.latitude, lokasi.longitude)
                val kendali = rememberKendaliPeta()
                LaunchedEffect(titik, kendali.siap) { kendali.ke(titik, 16.6) }
                Kartu {
                    Peta3D(
                        pusat = titik,
                        kendali = kendali,
                        zoomAwal = 16.0,
                        lokasiSaya = titik,
                        bisaDigeser = false,
                        modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(16.dp)),
                    )
                    BarisInfo(Icons.Outlined.Place, lokasi.alamat, tautan = "Geser", onTautan = onPilihDiPeta)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    if (state.mencariLokasi) "Mencari lokasimu…" else "Pakai lokasiku sekarang",
                    { if (viewModel.gpsMati()) bukaPengaturanLokasi(context) else minta() },
                    enabled = !state.mencariLokasi,
                    ikon = Icons.Default.MyLocation,
                )
                if (state.data.ktp.alamat.isNotBlank()) {
                    SecondaryButton("Pakai alamat di KTP", viewModel::pakaiAlamatKtp, enabled = !state.mencariLokasi, ikon = Icons.Outlined.Badge)
                }
                if (lokasi == null) SecondaryButton("Pilih sendiri di peta", onPilihDiPeta, ikon = Icons.Outlined.Map)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Patokan (boleh kosong)", style = BodyBold, color = Ink)
                SempatTextField(
                    value = state.data.patokan,
                    onValueChange = viewModel::ubahPatokan,
                    placeholder = "Contoh: depan masjid, pagar hijau",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
        }
        item {
            BarisCentang(
                "Saya setuju dengan aturan SemPat, dan data ini dipakai untuk menghubungkan donatur dan penerima.",
                state.setujuKetentuan,
                viewModel::ubahSetuju,
            )
            TautanTeks("Baca aturan dan privasi", onAturan)
        }
        state.pesanError?.let { item { ErrorBox(title = "Belum berhasil", message = it) } }
        if (state.nomorSudahTerdaftar) {
            item { SecondaryButton("Masuk pakai nomor ini", { viewModel.masukPakaiNomorIni(onMasuk) }) }
        }
    }
}
