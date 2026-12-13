package com.sempatapps.presentation.auth.register

import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.designsystem.component.PetunjukLangkah
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.imePadding
import com.sempatapps.domain.model.formatNoHp
import androidx.compose.foundation.layout.widthIn
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.ErrorBorder
import com.sempatapps.core.designsystem.Heading1
import com.sempatapps.core.designsystem.Heading2
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.Muted
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.ShadowCard
import com.sempatapps.core.designsystem.Sora
import com.sempatapps.core.designsystem.component.BackButton
import com.sempatapps.core.designsystem.component.ErrorBox
import com.sempatapps.core.designsystem.component.InfoBox
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SempatDialog
import kotlinx.coroutines.delay

/** Figma: "Daftar Donatur/Penerima - Kode Verifikasi" + "Pop up Kirim Ulang OTP". */
@Composable
fun KodeVerifikasiScreen(
    viewModel: RegisterViewModel,
    onBackClick: () -> Unit,
    onGantiNomor: () -> Unit,
    onKodeBenar: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var dialogTerkirim by rememberSaveable { mutableStateOf(false) }

    val sisaDetik = hitungMundur(state.bisaKirimUlangPada)
    LaunchedEffect(Unit) { viewModel.hapusError() }

    KodeVerifikasiContent(
        noHp = state.data.noHp,
        kode = state.kode,
        terisiOtomatis = state.kodeTerisiOtomatis,
        sisaDetik = sisaDetik,
        sedangProses = state.sedangProses,
        pesanError = state.pesanError,
        onKodeChange = viewModel::ubahKode,
        onKirimUlang = { viewModel.kirimUlang { dialogTerkirim = true } },
        onLanjut = { viewModel.cekKode(onKodeBenar) },
        onBackClick = onBackClick,
        onGantiNomor = onGantiNomor,
        langkah = 4,
    )

    if (dialogTerkirim) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_kode_terkirim,
            title = "Kode Terkirim",
            message = "Kode sebelumnya akan diganti dengan kode baru. Pastikan nomor HP kamu masih aktif",
            primaryText = "Oke",
            onPrimary = { dialogTerkirim = false },
            onDismiss = { dialogTerkirim = false },
        )
    }
}

/** Dipakai juga di layar Masuk (masuk pakai kode OTP), dengan judul "Masuk". */
@Composable
internal fun KodeVerifikasiContent(
    noHp: String,
    kode: String,
    terisiOtomatis: Boolean,
    sisaDetik: Long,
    sedangProses: Boolean,
    pesanError: String?,
    onKodeChange: (String) -> Unit,
    onKirimUlang: () -> Unit,
    onLanjut: () -> Unit,
    onBackClick: () -> Unit,
    onGantiNomor: () -> Unit,
    judul: String = "Daftar",
    /** Langkah ke berapa dari pendaftaran; null = bukan waktu daftar. */
    langkah: Int? = null,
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
            JudulDaftar(onBackClick, judul)
            Spacer(Modifier.height(16.dp))
            if (langkah != null) {
                LangkahDaftar(langkah)
                Spacer(Modifier.height(16.dp))
            }
            Text("Cek nomor HP", style = Heading2, color = Primary)
            Spacer(Modifier.height(2.dp))
            Text("Kode 6 angka sudah dikirim lewat WhatsApp ke ${formatNoHp(noHp)}", style = Body, color = Muted)
            TautanTeks("Nomornya salah? Ganti nomor", onGantiNomor)

            Spacer(Modifier.height(16.dp))
            val shape = RoundedCornerShape(12.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(18.dp, shape, spotColor = ShadowCard, ambientColor = ShadowCard)
                    .clip(shape)
                    .background(Canvas)
                    .padding(horizontal = 28.dp, vertical = 16.dp),
            ) {
                Text("Kode 6 angka", style = Heading3, color = Color.Black)
                Spacer(Modifier.height(24.dp))
                KotakKode(kode = kode, salah = pesanError != null, onChange = onKodeChange)
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (sisaDetik > 0) "Kirim ulang dalam %02d:%02d".format(sisaDetik / 60, sisaDetik % 60) else "Belum dapat kode?",
                        style = Body,
                        color = Ink,
                        modifier = Modifier.weight(1f),
                    )
                    val bisaKirim = sisaDetik == 0L && !sedangProses
                    Box(
                        contentAlignment = Alignment.CenterEnd,
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable(enabled = bisaKirim, role = Role.Button, onClick = onKirimUlang),
                    ) {
                        Text("Kirim ulang", style = BodyBold, color = if (bisaKirim) Primary else Muted, textAlign = TextAlign.End)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            when {
                pesanError != null -> ErrorBox(title = pesanError, message = null)
                terisiOtomatis -> InfoBox(R.drawable.ic_sparkle, "Kode sudah terisi otomatis ✓", textStyle = BodyBold)
            }

        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = if (sedangProses) "Memeriksa..." else "Lanjut",
            onClick = onLanjut,
            enabled = kode.length == 6 && !sedangProses,
        )
        Spacer(Modifier.height(30.dp))
    }
}

/** Sisa detik sampai tombol "Kirim Ulang" aktif lagi, berkurang tiap detik.
 * Dipakai juga di layar Masuk. */
@Composable
internal fun hitungMundur(sampai: Long): Long {
    var sisa by remember { mutableLongStateOf(0L) }
    LaunchedEffect(sampai) {
        while (true) {
            sisa = ((sampai - SystemClock.elapsedRealtime()) / 1000L).coerceAtLeast(0L)
            if (sisa == 0L) break
            delay(1000L)
        }
    }
    return sisa
}

private val NAMA_LANGKAH = listOf("pilih peran", "data diri", "lokasi", "cek nomor HP", "buat password")

/** Kemajuan pendaftaran, sama di semua layarnya. */
@Composable
internal fun LangkahDaftar(ke: Int) = PetunjukLangkah(ke, NAMA_LANGKAH.size, NAMA_LANGKAH[ke - 1])

/** Header "< Daftar" (Figma: Heading 1, 32). Dipakai juga di layar Buat Password dan Masuk. */
@Composable
internal fun JudulDaftar(onBackClick: () -> Unit, judul: String = "Daftar") {
    Spacer(Modifier.height(2.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(19.dp)) {
        BackButton(onBackClick = onBackClick)
        Text(judul, style = Heading1, color = Ink)
    }
}

/**
 * Enam kotak kode. Sebenarnya cuma satu BasicTextField tersembunyi;
 * kotak-kotaknya hanya tampilan dari isi field itu.
 */
@Composable
private fun KotakKode(kode: String, salah: Boolean, onChange: (String) -> Unit) {
    BasicTextField(
        value = kode,
        onValueChange = onChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        decorationBox = {
            // Lebar dibagi rata, jadi keenam kotak selalu muat di HP sekecil apa pun.
            Row(Modifier.widthIn(max = 340.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(6) { i ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .border(2.dp, if (salah) ErrorBorder else Primary, RoundedCornerShape(10.dp)),
                    ) {
                        Text(
                            text = kode.getOrNull(i)?.toString().orEmpty(),
                            style = TextStyle(fontFamily = Sora, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp),
                            color = Primary,
                        )
                    }
                }
            }
        },
    )
}

@Preview(widthDp = 402, heightDp = 874)
@Composable
private fun KodeVerifikasiPreview() {
    KodeVerifikasiContent(
        noHp = "81234567890",
        kode = "482915",
        terisiOtomatis = true,
        sisaDetik = 59,
        sedangProses = false,
        pesanError = null,
        onKodeChange = {},
        onKirimUlang = {},
        onLanjut = {},
        onBackClick = {},
        onGantiNomor = {},
    )
}
