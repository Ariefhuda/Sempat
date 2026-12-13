package com.sempatapps.presentation.umum

import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.designsystem.component.kerangkaNotifikasi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.LatarLembut
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.component.JudulBagian
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.PesanKosong
import com.sempatapps.core.designsystem.component.kalauSiap
import com.sempatapps.data.remote.NotifikasiDto
import com.sempatapps.data.repository.Muat
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.isiAtauNull
import com.sempatapps.data.repository.muat
import com.sempatapps.domain.model.berapaLama
import com.sempatapps.domain.model.kelompokHari
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotifikasiViewModel @Inject constructor(private val repository: SempatRepository) : ViewModel() {
    private val _daftar = MutableStateFlow<Muat<List<NotifikasiDto>>>(Muat.Memuat)
    val daftar = _daftar.asStateFlow()

    fun muatUlang() {
        viewModelScope.launch { _daftar.muat { repository.pakai { notifikasiSaya(it) } } }
    }

    fun tandaiSemua() {
        _daftar.update { lama -> Muat.Siap(lama.isiAtauNull?.map { it.copy(dibaca = true) } ?: return@update lama) }
        viewModelScope.launch { runCatching { repository.pakai { tandaiSemuaNotifikasiDibaca(it) } } }
    }

    fun tandaiDibaca(n: NotifikasiDto) {
        if (n.dibaca) return
        _daftar.update { lama ->
            val isi = lama.isiAtauNull ?: return@update lama
            Muat.Siap(isi.map { if (it.id == n.id) it.copy(dibaca = true) else it })
        }
        viewModelScope.launch { runCatching { repository.pakai { tandaiNotifikasiDibaca(it, n.id) } } }
    }
}

@Composable
fun NotifikasiScreen(onKembali: () -> Unit, onBuka: (String) -> Unit, viewModel: NotifikasiViewModel = hiltViewModel()) {
    val daftar by viewModel.daftar.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.muatUlang() }

    LayarSempat("Notifikasi", onKembali, onMuatUlang = viewModel::muatUlang) {
        kalauSiap(daftar, viewModel::muatUlang, kerangka = { kerangkaNotifikasi() }) { semua ->
            if (semua.isEmpty()) {
                item { PesanKosong("Belum ada kabar", "Permintaan, persetujuan, dan pangan baru di dekatmu akan muncul di sini.") }
            }
            if (semua.count { !it.dibaca } > 1) {
                item { TautanTeks("Tandai semua sudah dibaca", viewModel::tandaiSemua) }
            }
            semua.groupBy { kelompokHari(it.dibuatPada) }.forEach { (hari, isi) ->
                item(key = hari) { JudulBagian(hari) }
                items(isi, key = { it.id }) { n ->
                    Kartu(
                        warna = if (n.dibaca) Color.White else LatarLembut,
                        onClick = {
                            viewModel.tandaiDibaca(n)
                            n.tujuan?.let(onBuka)
                        },
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                when {
                                    n.tujuan?.startsWith("donasi") == true -> Icons.Outlined.Fastfood
                                    n.tujuan?.startsWith("pengajuan") == true -> Icons.Outlined.HowToReg
                                    else -> Icons.Outlined.Notifications
                                },
                                contentDescription = null,
                                tint = PrimaryDark,
                                modifier = Modifier.size(26.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(n.judul, style = BodyBold, color = Ink)
                                Text(n.pesan, style = Body)
                                Text(berapaLama(n.dibuatPada), style = Caption)
                            }
                            if (!n.dibaca) LabelStatus("Baru")
                        }
                    }
                }
            }
        }
    }
}
