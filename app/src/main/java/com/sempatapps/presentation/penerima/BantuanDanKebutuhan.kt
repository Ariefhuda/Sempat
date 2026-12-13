package com.sempatapps.presentation.penerima

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.Heading2
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.component.ErrorBox
import com.sempatapps.core.designsystem.component.KartuPangan
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.NadaLabel
import com.sempatapps.core.designsystem.component.PesanKosong
import com.sempatapps.core.designsystem.component.PilihanPil
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SempatTextField
import com.sempatapps.core.designsystem.component.TombolBahaya
import com.sempatapps.core.designsystem.component.kalauSiap
import com.sempatapps.data.remote.KebutuhanDto
import com.sempatapps.data.remote.PengajuanDto
import com.sempatapps.data.repository.Muat
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.muat
import com.sempatapps.data.repository.pesanPengguna
import com.sempatapps.domain.model.Kategori
import com.sempatapps.domain.model.tulisWaktu
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------- Tab Bantuan ----------

@HiltViewModel
class BantuanViewModel @Inject constructor(private val repository: SempatRepository) : ViewModel() {
    private val _daftar = MutableStateFlow<Muat<List<PengajuanDto>>>(Muat.Memuat)
    val daftar = _daftar.asStateFlow()

    suspend fun muatUlang() = _daftar.muat { repository.pakai { permintaanSaya(it) } }

    fun cobaLagi() {
        viewModelScope.launch { muatUlang() }
    }
}

@Composable
fun BantuanScreen(onCari: () -> Unit, onPengambilan: (String) -> Unit, viewModel: BantuanViewModel = hiltViewModel()) {
    val daftar by viewModel.daftar.collectAsStateWithLifecycle()
    var riwayat by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.muatUlang() } }

    LayarSempat("Bantuanku", onKembali = null, onMuatUlang = viewModel::cobaLagi) {
        item(key = "saring") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PilihanPil("Berjalan", !riwayat, { riwayat = false }, Modifier.weight(1f))
                PilihanPil("Riwayat", riwayat, { riwayat = true }, Modifier.weight(1f))
            }
        }
        kalauSiap(daftar, viewModel::cobaLagi) { semua ->
            val tampil = semua.filter { (it.status == "MENUNGGU" || it.status == "DISETUJUI") != riwayat }
                .sortedBy { if (it.status == "DISETUJUI") 0 else 1 }
            if (tampil.isEmpty()) {
                item {
                    if (riwayat) {
                        PesanKosong("Belum ada riwayat", "Pangan yang sudah kamu terima akan tersimpan di sini.")
                    } else {
                        PesanKosong("Belum ada permintaan", "Cari pangan di sekitarmu, lalu minta yang kamu butuhkan.", gambar = R.drawable.kategori_roti_kue, tombol = "Cari pangan", onTombol = onCari)
                    }
                }
            }
            items(tampil, key = { it.id }) { p ->
                val d = p.donasi
                KartuPangan(
                    nama = d?.nama ?: "Pangan",
                    keterangan = d?.let { "${it.jumlah}, dari ${it.namaDonatur}" }.orEmpty(),
                    fotoUrl = d?.fotoUrl,
                    kategori = d?.kategori.orEmpty(),
                    onClick = { onPengambilan(p.id) },
                ) {
                    when (p.status) {
                        "MENUNGGU" -> LabelStatus("Menunggu donatur", NadaLabel.HANGAT)
                        "DISETUJUI" -> LabelStatus("Ambil sebelum ${d?.batasAmbil?.let(::tulisWaktu) ?: "-"}", NadaLabel.BIRU)
                        "DITERIMA" -> LabelStatus("Sudah diterima")
                        "DITOLAK" -> LabelStatus("Tidak disetujui", NadaLabel.ABU)
                        "HABIS" -> LabelStatus("Waktu habis", NadaLabel.ABU)
                        "TIDAK_DATANG" -> LabelStatus("Tidak diambil", NadaLabel.ABU)
                        else -> LabelStatus("Dibatalkan", NadaLabel.ABU)
                    }
                }
            }
        }
    }
}

// ---------- Tulis kebutuhan ----------

data class IsianKebutuhan(
    val termuat: Boolean = false,
    val kategori: Kategori = Kategori.SIAP_SAJI,
    val orang: Int = 1,
    val keterangan: String = "",
    val aktif: Boolean = false,
    val menyimpan: Boolean = false,
    val galat: String? = null,
)

@HiltViewModel
class KebutuhanViewModel @Inject constructor(private val repository: SempatRepository) : ViewModel() {
    private val _isian = MutableStateFlow(IsianKebutuhan())
    val isian = _isian.asStateFlow()

    init {
        viewModelScope.launch {
            val lama = runCatching { repository.pakai { kebutuhanSaya(it) } }.getOrNull()
            _isian.update {
                if (lama == null) it.copy(termuat = true)
                else it.copy(termuat = true, kategori = Kategori.dari(lama.kategori), orang = lama.jumlahOrang, keterangan = lama.keterangan, aktif = lama.aktif)
            }
        }
    }

    fun ubah(ganti: (IsianKebutuhan) -> IsianKebutuhan) = _isian.update { ganti(it).copy(galat = null) }

    fun simpan(aktif: Boolean, selesai: () -> Unit) {
        val isi = _isian.value
        if (isi.menyimpan) return
        _isian.update { it.copy(menyimpan = true, galat = null) }
        viewModelScope.launch {
            try {
                repository.pakai { ubahKebutuhan(it, KebutuhanDto(isi.kategori.nama, isi.orang, isi.keterangan.trim(), aktif)) }
                selesai()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isian.update { it.copy(galat = e.pesanPengguna()) }
            } finally {
                _isian.update { it.copy(menyimpan = false) }
            }
        }
    }
}

@Composable
fun KebutuhanScreen(onKembali: () -> Unit, viewModel: KebutuhanViewModel = hiltViewModel()) {
    val isi by viewModel.isian.collectAsStateWithLifecycle()
    LayarSempat(
        "Kebutuhanku",
        onKembali,
        bawah = {
            PrimaryButton(
                if (isi.menyimpan) "Menyimpan…" else if (isi.aktif) "Simpan perubahan" else "Tampilkan ke donatur",
                { viewModel.simpan(true, onKembali) },
                enabled = isi.termuat && !isi.menyimpan,
            )
            if (isi.aktif) TombolBahaya("Sudah tidak butuh", { viewModel.simpan(false, onKembali) }, enabled = !isi.menyimpan)
        },
    ) {
        item { Text("Donatur di sekitarmu akan melihat nama, foto, daerah, dan isi di bawah ini. Alamat dan nomor HP tidak ditampilkan.", style = Body) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Butuh apa?", style = BodyBold, color = Ink)
                Kategori.entries.chunked(2).forEach { baris ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        baris.forEach { k -> PilihanPil(k.nama, isi.kategori == k, { viewModel.ubah { it.copy(kategori = k) } }, Modifier.weight(1f).fillMaxHeight()) }
                        if (baris.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Untuk berapa orang?", style = BodyBold, color = Ink)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TombolHitung(Icons.Default.Remove, "Kurangi", isi.orang > 1) { viewModel.ubah { it.copy(orang = (it.orang - langkah(it.orang - 1)).coerceAtLeast(1)) } }
                    Text("${isi.orang} orang", style = Heading2, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    TombolHitung(Icons.Default.Add, "Tambah", isi.orang < 500) { viewModel.ubah { it.copy(orang = (it.orang + langkah(it.orang)).coerceAtMost(500)) } }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cerita singkat (boleh kosong)", style = BodyBold, color = Ink)
                SempatTextField(
                    isi.keterangan,
                    { v -> viewModel.ubah { it.copy(keterangan = v.take(300)) } },
                    "Contoh: untuk makan malam anak-anak",
                    singleLine = false,
                    minHeight = 100.dp,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Text("Jangan tulis alamat lengkap atau nomor HP di sini.", style = Caption)
            }
        }
        isi.galat?.let { item { ErrorBox("Belum tersimpan", it) } }
    }
}

/** Di atas 10 orang naik per 5, supaya panti atau yayasan tidak perlu menekan puluhan kali. */
private fun langkah(orang: Int) = if (orang >= 10) 5 else 1

@Composable
private fun TombolHitung(ikon: androidx.compose.ui.graphics.vector.ImageVector, label: String, aktif: Boolean, onClick: () -> Unit) {
    OutlinedIconButton(onClick = onClick, enabled = aktif, shape = CircleShape, modifier = Modifier.size(60.dp)) {
        Icon(ikon, contentDescription = label, tint = PrimaryDark)
    }
}
