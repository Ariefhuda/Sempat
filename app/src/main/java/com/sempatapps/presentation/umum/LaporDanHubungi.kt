package com.sempatapps.presentation.umum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.component.ErrorBox
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.PilihanPil
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.core.designsystem.component.SempatTextField
import com.sempatapps.data.remote.LaporRequest
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.pesanPengguna
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Ke mana laporannya dikirim. */
enum class JenisLapor { PANGAN, ORANG, HUBUNGI }

data class KeadaanLapor(val mengirim: Boolean = false, val terkirim: Boolean = false, val galat: String? = null)

@HiltViewModel
class LaporViewModel @Inject constructor(private val repository: SempatRepository) : ViewModel() {
    private val _keadaan = MutableStateFlow(KeadaanLapor())
    val keadaan = _keadaan.asStateFlow()

    fun kirim(jenis: JenisLapor, id: String, alasan: String, cerita: String) {
        if (_keadaan.value.mengirim) return
        _keadaan.value = KeadaanLapor(mengirim = true)
        viewModelScope.launch {
            try {
                val isi = LaporRequest(alasan, cerita.trim())
                repository.pakai {
                    when (jenis) {
                        JenisLapor.PANGAN -> laporPangan(it, id, isi)
                        JenisLapor.ORANG -> laporOrang(it, id, isi)
                        JenisLapor.HUBUNGI -> hubungiPengelola(it, isi)
                    }
                }
                _keadaan.value = KeadaanLapor(terkirim = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _keadaan.update { it.copy(mengirim = false, galat = e.pesanPengguna()) }
            }
        }
    }
}

private val ALASAN_PANGAN = listOf("Tidak layak dimakan", "Bukan makanan", "Diminta membayar", "Foto atau tulisan tidak pantas", "Lainnya")
private val ALASAN_ORANG = listOf("Meminta uang", "Kata-katanya kasar", "Tidak datang atau tidak memberi", "Membuatku merasa tidak aman", "Lainnya")
private val ALASAN_HUBUNGI = listOf("Aplikasinya bermasalah", "Aku bingung caranya", "Akunku bermasalah", "Punya saran", "Lainnya")

/** Laporkan pangan atau orang, dan tulis pesan ke pengelola. Ketiganya sama: pilih masalahnya, boleh tambah cerita. */
@Composable
fun LaporScreen(jenis: JenisLapor, id: String, onKembali: () -> Unit, viewModel: LaporViewModel = hiltViewModel()) {
    val keadaan by viewModel.keadaan.collectAsStateWithLifecycle()
    var alasan by rememberSaveable { mutableStateOf<String?>(null) }
    var cerita by rememberSaveable { mutableStateOf("") }
    val wajibCerita = jenis == JenisLapor.HUBUNGI || alasan == "Lainnya"
    val kurang = when {
        alasan == null -> "Pilih masalahnya dulu"
        wajibCerita && cerita.isBlank() -> "Ceritakan sedikit masalahnya"
        else -> null
    }

    LayarSempat(
        judul = when (jenis) {
            JenisLapor.PANGAN -> "Laporkan pangan"
            JenisLapor.ORANG -> "Laporkan orang"
            JenisLapor.HUBUNGI -> "Hubungi kami"
        },
        onKembali = onKembali,
        bawah = {
            PrimaryButton(
                if (keadaan.mengirim) "Mengirim…" else "Kirim",
                { alasan?.let { viewModel.kirim(jenis, id, it, cerita) } },
                enabled = kurang == null && !keadaan.mengirim,
            )
            if (kurang != null) Text(kurang, style = Caption)
        },
    ) {
        item {
            Text(
                when (jenis) {
                    JenisLapor.PANGAN -> "Donaturnya tidak tahu siapa yang melapor. Pangan yang dilaporkan banyak orang disembunyikan, lalu diperiksa."
                    JenisLapor.ORANG -> "Orangnya tidak diberi tahu siapa yang melapor. Kalau kamu dalam bahaya, hubungi polisi di 110."
                    JenisLapor.HUBUNGI -> "Ceritakan masalahmu. Kalau perlu dibalas, kami menghubungi nomor HP di akunmu."
                },
                style = Body,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Apa masalahnya?", style = BodyBold, color = Ink)
                val pilihan = when (jenis) {
                    JenisLapor.PANGAN -> ALASAN_PANGAN
                    JenisLapor.ORANG -> ALASAN_ORANG
                    JenisLapor.HUBUNGI -> ALASAN_HUBUNGI
                }
                pilihan.forEach { a -> PilihanPil(a, alasan == a, { alasan = a }, Modifier.fillMaxWidth()) }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (wajibCerita) "Ceritakan" else "Ceritakan (boleh kosong)", style = BodyBold, color = Ink)
                SempatTextField(
                    value = cerita,
                    onValueChange = { cerita = it.take(500) },
                    placeholder = "Apa yang terjadi?",
                    singleLine = false,
                    minHeight = 110.dp,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
        }
        keadaan.galat?.let { item { ErrorBox("Belum terkirim", it) } }
    }

    if (keadaan.terkirim) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_berhasil,
            title = "Sudah kami terima",
            message = if (jenis == JenisLapor.HUBUNGI) "Terima kasih sudah memberi tahu kami." else "Terima kasih sudah ikut menjaga SemPat. Kami periksa secepatnya.",
            primaryText = "Selesai",
            onPrimary = onKembali,
            onDismiss = onKembali,
        )
    }
}
