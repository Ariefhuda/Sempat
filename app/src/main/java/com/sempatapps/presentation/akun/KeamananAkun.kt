package com.sempatapps.presentation.akun

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.ErrorText
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.ErrorBox
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.core.designsystem.component.SempatTextField
import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.designsystem.component.TombolBahaya
import com.sempatapps.data.local.SessionStore
import com.sempatapps.data.remote.GantiPasswordRequest
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.pesanPengguna
import com.sempatapps.presentation.auth.register.hitungMundur
import com.sempatapps.push.PendaftarPush
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class KeadaanKeamanan(
    val sibuk: Boolean = false,
    val galat: String? = null,
    /** true = lupa password yang sekarang, jadi dibuktikan dengan kode WhatsApp. */
    val pakaiKode: Boolean = false,
    val bisaKirimUlangPada: Long = 0L,
    val selesai: Boolean = false,
)

@HiltViewModel
class KeamananViewModel @Inject constructor(
    private val repository: SempatRepository,
    private val sessions: SessionStore,
    private val push: PendaftarPush,
) : ViewModel() {
    private val _keadaan = MutableStateFlow(KeadaanKeamanan())
    val keadaan = _keadaan.asStateFlow()

    fun hapusGalat() = _keadaan.update { it.copy(galat = null) }

    fun kirimKode() = jalankan {
        val noHp = repository.pakai { profilSaya(it) }.noHp
        val otp = repository.pakai { kirimOtpMasuk(noHp) }
        _keadaan.update { it.copy(pakaiKode = true, bisaKirimUlangPada = SystemClock.elapsedRealtime() + otp.kirimUlangDetik * 1000L) }
    }

    fun gantiPassword(lama: String, kode: String, baru: String) = jalankan {
        val isi = if (_keadaan.value.pakaiKode) GantiPasswordRequest(baru, kode = kode) else GantiPasswordRequest(baru, passwordLama = lama)
        // Token lama tidak berlaku lagi setelah ini, di HP mana pun.
        sessions.gantiToken(repository.pakai { gantiPassword(it, isi) }.token)
        push.daftarkan()
        _keadaan.update { it.copy(selesai = true) }
    }

    fun hapusAkun(password: String) = jalankan {
        repository.pakai { hapusAkun(it, password) }
        _keadaan.update { it.copy(selesai = true) }
    }

    private fun jalankan(aksi: suspend () -> Unit) {
        if (_keadaan.value.sibuk) return
        _keadaan.update { it.copy(sibuk = true, galat = null) }
        viewModelScope.launch {
            try {
                aksi()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _keadaan.update { it.copy(galat = e.pesanPengguna()) }
            } finally {
                _keadaan.update { it.copy(sibuk = false) }
            }
        }
    }
}

@Composable
fun GantiPasswordScreen(onKembali: () -> Unit, viewModel: KeamananViewModel = hiltViewModel()) {
    val keadaan by viewModel.keadaan.collectAsStateWithLifecycle()
    var lama by rememberSaveable { mutableStateOf("") }
    var kode by rememberSaveable { mutableStateOf("") }
    var baru by rememberSaveable { mutableStateOf("") }
    val sisaDetik = hitungMundur(keadaan.bisaKirimUlangPada)
    val kurang = when {
        keadaan.pakaiKode && kode.length < 6 -> "Isi 6 angka dari WhatsApp"
        !keadaan.pakaiKode && lama.isEmpty() -> "Isi password yang sekarang"
        baru.length < 8 -> "Password baru minimal 8 huruf atau angka"
        else -> null
    }

    LayarSempat(
        "Ganti password",
        onKembali,
        bawah = {
            PrimaryButton(
                if (keadaan.sibuk) "Menyimpan…" else "Simpan password baru",
                { viewModel.gantiPassword(lama, kode, baru) },
                enabled = kurang == null && !keadaan.sibuk,
            )
            if (kurang != null) Text(kurang, style = Caption)
        },
    ) {
        item {
            if (keadaan.pakaiKode) {
                Isian("Kode dari WhatsApp") {
                    SempatTextField(
                        kode,
                        { kode = it.filter(Char::isDigit).take(6); viewModel.hapusGalat() },
                        "6 angka",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    )
                    if (sisaDetik > 0) {
                        Text("Belum dapat? Bisa kirim ulang dalam $sisaDetik detik.", style = Caption)
                    } else {
                        TautanTeks("Kirim ulang kode", viewModel::kirimKode)
                    }
                }
            } else {
                Isian("Password yang sekarang") {
                    SempatTextField(
                        lama,
                        { lama = it; viewModel.hapusGalat() },
                        "Ketik password",
                        isPassword = true,
                        minHeight = 60.dp,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )
                    TautanTeks("Lupa? Kirim kode ke WhatsApp", viewModel::kirimKode)
                }
            }
        }
        item {
            Isian("Password baru") {
                SempatTextField(
                    baru,
                    { baru = it; viewModel.hapusGalat() },
                    "Minimal 8 huruf atau angka",
                    isPassword = true,
                    minHeight = 60.dp,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
                Text("Tekan gambar mata untuk melihat yang kamu ketik. Kalau akun ini juga terbuka di HP lain, di sana perlu masuk lagi.", style = Caption)
            }
        }
        keadaan.galat?.let { item { ErrorBox("Belum berhasil", it) } }
    }

    if (keadaan.selesai) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_berhasil,
            title = "Password sudah diganti",
            message = "Pakai password baru kalau nanti perlu masuk lagi.",
            primaryText = "Selesai",
            onPrimary = onKembali,
            onDismiss = onKembali,
        )
    }
}

@Composable
fun HapusAkunScreen(onKembali: () -> Unit, onTerhapus: () -> Unit, onGantiPassword: () -> Unit, viewModel: KeamananViewModel = hiltViewModel()) {
    val keadaan by viewModel.keadaan.collectAsStateWithLifecycle()
    var password by rememberSaveable { mutableStateOf("") }
    var tanya by rememberSaveable { mutableStateOf(false) }

    LayarSempat(
        "Hapus akun",
        onKembali,
        bawah = {
            SecondaryButton("Tidak jadi", onKembali, enabled = !keadaan.sibuk)
            TombolBahaya(if (keadaan.sibuk) "Menghapus…" else "Hapus akunku", { tanya = true }, enabled = password.isNotEmpty() && !keadaan.sibuk)
        },
    ) {
        item {
            Kartu {
                Text("Yang terjadi kalau akun dihapus", style = Title)
                Text("Nama, nomor HP, alamat, dan fotomu dihapus. Ini tidak bisa dikembalikan.", style = Body)
                Text("Pangan dan permintaan yang masih berjalan dibatalkan, dan orangnya diberi tahu.", style = Body)
                Text("Nomor HP-mu bisa dipakai untuk daftar lagi.", style = Body)
            }
        }
        item {
            Isian("Ketik password untuk memastikan ini kamu") {
                SempatTextField(
                    password,
                    { password = it; viewModel.hapusGalat() },
                    "Password",
                    isPassword = true,
                    minHeight = 60.dp,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
                TautanTeks("Lupa password", onGantiPassword)
            }
        }
        keadaan.galat?.let { item { ErrorBox("Belum berhasil", it) } }
    }

    if (tanya) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_batalkan,
            title = "Yakin hapus akun?",
            message = "Semua datamu hilang dan tidak bisa dikembalikan.",
            secondaryText = "Tidak jadi",
            primaryText = "Ya, hapus",
            onPrimary = {
                tanya = false
                viewModel.hapusAkun(password)
            },
            onDismiss = { tanya = false },
        )
    }
    if (keadaan.selesai) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_keluar_akun,
            title = "Akunmu sudah dihapus",
            message = "Terima kasih sudah pernah berbagi lewat SemPat.",
            primaryText = "Selesai",
            onPrimary = onTerhapus,
            onDismiss = onTerhapus,
            dismissible = false,
        )
    }
}

@Composable
private fun Isian(judul: String, isi: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(judul, style = BodyBold, color = Ink)
        isi()
    }
}
