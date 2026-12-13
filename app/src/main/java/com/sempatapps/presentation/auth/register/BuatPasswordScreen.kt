package com.sempatapps.presentation.auth.register

import com.sempatapps.core.designsystem.PrimaryDark
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.ErrorText
import com.sempatapps.core.designsystem.Heading2
import com.sempatapps.core.designsystem.Muted
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.component.ErrorBox
import com.sempatapps.core.designsystem.component.InfoBox
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.core.designsystem.component.SempatTextField

/** Figma: "Daftar Donatur/Penerima - Buat Password" + "Pop up Berhasil Daftar". */
@Composable
fun BuatPasswordScreen(
    viewModel: RegisterViewModel,
    onBackClick: () -> Unit,
    onMulai: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var password by rememberSaveable { mutableStateOf("") }
    var ulangi by rememberSaveable { mutableStateOf("") }
    var cekIsian by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.hapusError() }

    // Langsung ditunjukkan sambil mengetik, tidak menunggu tombol Simpan.
    val kurang = 8 - password.length
    val salahPassword = when {
        password.isEmpty() -> if (cekIsian) "Isi password dulu" else null
        kurang > 0 -> "Kurang $kurang huruf atau angka lagi"
        else -> null
    }
    val salahUlangi = when {
        kurang > 0 -> null
        ulangi.isEmpty() -> if (cekIsian) "Ketik lagi passwordnya" else null
        ulangi == password -> null
        !cekIsian && password.startsWith(ulangi) -> null
        else -> "Belum sama dengan password di atas"
    }

    BuatPasswordContent(
        password = password,
        ulangi = ulangi,
        salahPassword = salahPassword,
        salahUlangi = salahUlangi,
        pesanError = state.pesanError,
        sedangProses = state.sedangProses,
        onPasswordChange = { password = it },
        onUlangiChange = { ulangi = it },
        onBackClick = onBackClick,
        onSimpan = {
            cekIsian = true
            if (password.length >= 8 && password == ulangi) viewModel.simpanPassword(password)
        },
    )

    if (state.daftarBerhasil) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_daftar_berhasil,
            title = "Akunmu sudah jadi",
            message = "Selamat datang di SemPat. Yuk, mulai!",
            primaryText = "Mulai",
            onPrimary = onMulai,
            onDismiss = onMulai,
            dismissible = false,
        )
    }
}

@Composable
private fun BuatPasswordContent(
    password: String,
    ulangi: String,
    salahPassword: String?,
    salahUlangi: String?,
    pesanError: String?,
    sedangProses: Boolean,
    onPasswordChange: (String) -> Unit,
    onUlangiChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onSimpan: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
    ) {
        // Isi bisa digulir; tombol di bawahnya selalu terlihat, juga waktu papan ketik terbuka.
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            JudulDaftar(onBackClick)
            Spacer(Modifier.height(16.dp))
            LangkahDaftar(5)
            Spacer(Modifier.height(16.dp))
            Text("Buat password", style = Heading2, color = Primary)
            Spacer(Modifier.height(2.dp))
            Text("Dipakai kalau kamu perlu masuk lagi, misalnya saat ganti HP.", style = Body, color = Muted)

            Spacer(Modifier.height(32.dp))
            Text("Password", style = BodyBold, color = Color.Black)
            SempatTextField(
                value = password,
                onValueChange = onPasswordChange,
                placeholder = "Minimal 8 huruf atau angka",
                isPassword = true,
                isError = salahPassword != null,
                minHeight = 60.dp,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            PesanKolom(salahPassword, beres = if (password.length >= 8) "Panjangnya sudah cukup" else null)
            Spacer(Modifier.height(16.dp))
            Text("Ulangi password", style = BodyBold, color = Color.Black)
            SempatTextField(
                value = ulangi,
                onValueChange = onUlangiChange,
                placeholder = "Ketik lagi password yang sama",
                isPassword = true,
                isError = salahUlangi != null,
                minHeight = 60.dp,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onSelesai = onSimpan,
            )
            PesanKolom(salahUlangi, beres = if (password.length >= 8 && ulangi == password) "Sudah sama" else null)
            Spacer(Modifier.height(16.dp))
            InfoBox(R.drawable.ic_shield_check, "Setelah daftar, kamu langsung masuk dan tidak perlu masuk lagi di HP ini.")
            if (pesanError != null) {
                Spacer(Modifier.height(16.dp))
                ErrorBox(title = "Gagal mendaftar.", message = pesanError)
            }

        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = if (sedangProses) "Menyimpan..." else "Simpan",
            onClick = onSimpan,
            enabled = !sedangProses,
        )
        Spacer(Modifier.height(20.dp))
    }
}

/** Pesan di bawah kolom: merah kalau salah, hijau kalau sudah [beres]. */
@Composable
private fun PesanKolom(salah: String?, beres: String?) {
    val teks = salah ?: beres ?: return
    Text(teks, style = Caption, color = if (salah != null) ErrorText else PrimaryDark, modifier = Modifier.padding(top = 4.dp))
}

@Preview(widthDp = 402, heightDp = 874)
@Composable
private fun BuatPasswordPreview() {
    BuatPasswordContent(
        password = "",
        ulangi = "",
        salahPassword = null,
        salahUlangi = null,
        pesanError = null,
        sedangProses = false,
        onPasswordChange = {},
        onUlangiChange = {},
        onBackClick = {},
        onSimpan = {},
    )
}
