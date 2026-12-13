package com.sempatapps.presentation.donatur

import com.sempatapps.data.repository.isiAtauNull
import androidx.compose.material.icons.outlined.Replay
import java.time.Duration
import java.time.Instant
import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.designsystem.component.KotakDialog
import com.sempatapps.core.designsystem.component.PesanDialog
import com.sempatapps.core.designsystem.component.kerangkaDetail
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShareLocation
import androidx.compose.material.icons.outlined.VolunteerActivism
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.BarisInfo
import com.sempatapps.core.designsystem.component.FotoOrang
import com.sempatapps.core.designsystem.component.FotoPangan
import com.sempatapps.core.designsystem.component.JudulBagian
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.NadaLabel
import com.sempatapps.core.designsystem.component.PesanKosong
import com.sempatapps.core.designsystem.component.PilihanPil
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.core.designsystem.component.TombolBahaya
import com.sempatapps.core.designsystem.component.kalauSiap
import com.sempatapps.data.remote.DonasiDto
import com.sempatapps.data.remote.PengajuanDto
import com.sempatapps.data.repository.Muat
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.muat
import com.sempatapps.data.repository.pesanPengguna
import com.sempatapps.domain.model.tulisJarak
import com.sempatapps.domain.model.tulisWaktu
import com.sempatapps.navigation.DonasiRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------- Tab Pangan ----------

@HiltViewModel
class PanganSayaViewModel @Inject constructor(private val repository: SempatRepository) : ViewModel() {
    private val _daftar = MutableStateFlow<Muat<List<DonasiDto>>>(Muat.Memuat)
    val daftar = _daftar.asStateFlow()

    suspend fun muatUlang() = _daftar.muat { repository.pakai { donasiSaya(it) } }

    fun cobaLagi() {
        viewModelScope.launch { muatUlang() }
    }
}

@Composable
fun PanganSayaScreen(onBagikan: () -> Unit, onDonasi: (String) -> Unit, viewModel: PanganSayaViewModel = hiltViewModel()) {
    val daftar by viewModel.daftar.collectAsStateWithLifecycle()
    var selesai by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.muatUlang() } }

    LayarSempat("Panganku", onKembali = null, onMuatUlang = viewModel::cobaLagi) {
        item(key = "saring") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PilihanPil("Berjalan", !selesai, { selesai = false }, Modifier.weight(1f))
                PilihanPil("Riwayat", selesai, { selesai = true }, Modifier.weight(1f))
            }
        }
        kalauSiap(daftar, viewModel::cobaLagi) { semua ->
            val tampil = semua.filter { it.berjalan != selesai }
            if (tampil.isEmpty()) {
                item {
                    if (selesai) {
                        PesanKosong("Belum ada riwayat", "Pangan yang sudah diambil penerima akan tersimpan di sini.")
                    } else {
                        PesanKosong("Belum ada donasi berjalan", "Punya makanan berlebih? Bagikan ke orang di sekitarmu.", gambar = R.drawable.kategori_makanan_siap_saji, tombol = "Bagikan pangan", onTombol = onBagikan)
                    }
                }
            }
            // Yang menunggu jawaban donatur selalu paling atas.
            items(tampil.sortedByDescending { if (selesai) 0 else it.urutanPenting }, key = { it.id }) { d ->
                KartuDonasi(d) { onDonasi(d.id) }
            }
            if (!selesai && tampil.isNotEmpty()) {
                item { SecondaryButton("Bagikan pangan lain", onBagikan, ikon = Icons.Outlined.VolunteerActivism) }
            }
        }
    }
}

// ---------- Satu pangan dan permintaannya ----------

data class IsiDonasi(val donasi: DonasiDto, val permintaan: List<PengajuanDto>)

@HiltViewModel
class DonasiViewModel @Inject constructor(
    simpanan: SavedStateHandle,
    private val repository: SempatRepository,
) : ViewModel() {
    private val id = simpanan.toRoute<DonasiRoute>().id

    private val _isi = MutableStateFlow<Muat<IsiDonasi>>(Muat.Memuat)
    val isi = _isi.asStateFlow()
    private val _sibuk = MutableStateFlow(false)
    val sibuk = _sibuk.asStateFlow()
    private val _galat = MutableStateFlow<String?>(null)
    val galat = _galat.asStateFlow()

    suspend fun segarkanTerus() {
        while (true) {
            ambil()
            delay(10_000)
        }
    }

    private suspend fun ambil() = _isi.muat { repository.pakai { IsiDonasi(donasi(it, id), permintaanUntuk(it, id)) } }

    fun cobaLagi() {
        viewModelScope.launch { ambil() }
    }

    fun setujui(pengajuanId: String, selesai: (String) -> Unit) = jalankan {
        repository.pakai { jawabPermintaan(it, pengajuanId, "setujui") }
        selesai(pengajuanId)
    }

    fun tolak(pengajuanId: String) = jalankan { repository.pakai { jawabPermintaan(it, pengajuanId, "tolak") } }

    fun ubahWaktu(batas: Instant) = jalankan { repository.pakai { ubahWaktu(it, id, batas.toString()) } }

    fun batalkan() = jalankan { repository.pakai { batalkanDonasi(it, id) } }

    fun galatDitampilkan() {
        _galat.value = null
    }

    private fun jalankan(aksi: suspend () -> Unit) {
        if (_sibuk.value) return
        _sibuk.value = true
        viewModelScope.launch {
            try {
                aksi()
                ambil()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _galat.value = e.pesanPengguna()
            } finally {
                _sibuk.value = false
            }
        }
    }
}

@Composable
fun DonasiScreen(onKembali: () -> Unit, onPengambilan: (String) -> Unit, onBagikanLagi: (String) -> Unit, viewModel: DonasiViewModel = hiltViewModel()) {
    val isi by viewModel.isi.collectAsStateWithLifecycle()
    val sibuk by viewModel.sibuk.collectAsStateWithLifecycle()
    val galat by viewModel.galat.collectAsStateWithLifecycle()
    var tanyaBatal by rememberSaveable { mutableStateOf(false) }
    var pilihWaktu by rememberSaveable { mutableStateOf(false) }
    // Id permintaan yang akan dijawab; keduanya tidak bisa ditarik lagi, jadi selalu ditanya dulu.
    var akanDisetujui by rememberSaveable { mutableStateOf<String?>(null) }
    var akanDitolak by rememberSaveable { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.segarkanTerus() } }

    LayarSempat("Detail pangan", onKembali) {
        kalauSiap(isi, viewModel::cobaLagi, kerangka = { kerangkaDetail() }) { (d, permintaan) ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FotoPangan(d.fotoUrl, d.kategori, Modifier.fillMaxWidth().height(if (d.fotoUrl == null) 120.dp else 190.dp))
                    Text(d.nama, style = Heading3)
                    Text("${d.jumlah}, ${d.kategori}", style = Body)
                }
            }
            if (d.disembunyikan && d.status != "DIHAPUS") {
                item {
                    PesanKosong("Sedang diperiksa", "Pangan ini dilaporkan beberapa orang, jadi sementara tidak tampil ke penerima. Kami kabari hasilnya.")
                }
            }
            // Server menutup yang habis tiap beberapa menit; sebelum itu layarnya sudah harus benar.
            val habis = d.status == "HABIS" || (d.status == "TERSEDIA" && d.lewatBatas())
            val aktif = permintaan.firstOrNull { it.status == "DISETUJUI" || it.status == "DITERIMA" }
            val menunggu = permintaan.filter { it.status == "MENUNGGU" }
            when {
                aktif != null -> {
                    item { JudulBagian(if (aktif.status == "DITERIMA") "Sudah diterima oleh" else "Akan diambil oleh") }
                    item {
                        Kartu {
                            OrangMeminta(aktif)
                            PrimaryButton(if (aktif.status == "DITERIMA") "Lihat rinciannya" else "Buka pengambilan", { onPengambilan(aktif.id) })
                        }
                    }
                }
                d.status == "DIBATALKAN" -> item { PesanKosong("Donasi dibatalkan", "Pangan ini sudah tidak tampil ke penerima.") }
                d.status == "DIHAPUS" -> item { PesanKosong("Dihapus pengelola", "Pangan ini tidak sesuai aturan SemPat. Kalau ini keliru, tulis lewat Hubungi kami di Profil.") }
                habis -> item {
                    PesanKosong(
                        "Waktu ambil sudah habis",
                        "Pangan ini tidak tampil lagi ke penerima. Kalau masih layak dimakan, tambah waktunya.",
                        tombol = "Tambah waktu",
                        onTombol = { pilihWaktu = true },
                    )
                }
                else -> {
                    item { JudulBagian(if (menunggu.isEmpty()) "Permintaan" else "${menunggu.size} permintaan menunggu") }
                    if (menunggu.isEmpty()) {
                        item {
                            PesanKosong("Belum ada yang meminta", "Kami kabari begitu ada yang meminta. Aplikasinya boleh ditutup.")
                        }
                    }
                    items(menunggu, key = { it.id }) { p ->
                        Kartu {
                            OrangMeminta(p)
                            if (p.catatan.isNotBlank()) Text("“${p.catatan}”", style = Body)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SecondaryButton("Tolak", { akanDitolak = p.id }, Modifier.weight(1f), enabled = !sibuk)
                                PrimaryButton("Setujui", { akanDisetujui = p.id }, Modifier.weight(1f), enabled = !sibuk)
                            }
                        }
                    }
                    if (menunggu.size > 1) item { Text("Kalau satu disetujui, yang lain otomatis diberi tahu bahwa pangannya sudah ada yang ambil.", style = Caption) }
                }
            }
            item {
                Kartu {
                    BarisInfo(
                        Icons.Outlined.Schedule,
                        "Ambil sebelum ${tulisWaktu(d.batasAmbil)}",
                        tautan = "Ubah".takeIf { d.berjalan || d.status == "HABIS" },
                        onTautan = { pilihWaktu = true },
                    )
                    BarisInfo(Icons.Outlined.Place, d.alamatAmbil, keterangan = d.patokan.ifBlank { null }?.let { "Patokan: $it" })
                    BarisInfo(Icons.Outlined.ShareLocation, "Ditawarkan sampai ${d.radiusKm} km")
                    if (d.catatan.isNotBlank()) Text(d.catatan, style = Body)
                }
            }
            if (d.status == "TERSEDIA" || d.status == "DIPROSES") {
                item { TombolBahaya("Batalkan donasi", { tanyaBatal = true }, enabled = !sibuk) }
            } else if (d.status != "DIHAPUS") {
                item { SecondaryButton("Bagikan lagi", { onBagikanLagi(d.id) }, ikon = Icons.Outlined.Replay) }
            }
        }
    }
    galat?.let { PesanDialog(it, viewModel::galatDitampilkan) }

    val semuaPermintaan = isi.isiAtauNull?.permintaan.orEmpty()
    semuaPermintaan.firstOrNull { it.id == akanDisetujui }?.let { p ->
        val lain = semuaPermintaan.count { it.status == "MENUNGGU" } - 1
        DialogSetujui(p, lain, onTutup = { akanDisetujui = null }) {
            akanDisetujui = null
            viewModel.setujui(p.id, onPengambilan)
        }
    }
    semuaPermintaan.firstOrNull { it.id == akanDitolak }?.let { p ->
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_batalkan,
            title = "Tolak permintaan ini?",
            message = "${p.namaPenerima} akan diberi tahu dan bisa mencari pangan lain.",
            secondaryText = "Tidak jadi",
            primaryText = "Ya, tolak",
            onPrimary = {
                akanDitolak = null
                viewModel.tolak(p.id)
            },
            onDismiss = { akanDitolak = null },
        )
    }
    if (pilihWaktu) {
        DialogWaktuAmbil(onTutup = { pilihWaktu = false }) {
            pilihWaktu = false
            viewModel.ubahWaktu(it)
        }
    }

    if (tanyaBatal) {
        SempatDialog(
            illustrationRes = R.drawable.popup_cancel_donation,
            title = "Batalkan donasi ini?",
            message = "Penerima yang sudah meminta akan diberi tahu. Ini tidak bisa dikembalikan.",
            secondaryText = "Tidak jadi",
            primaryText = "Ya, batalkan",
            onPrimary = {
                tanyaBatal = false
                viewModel.batalkan()
            },
            onDismiss = { tanyaBatal = false },
        )
    }
}

/** Menyetujui membuka alamat dan nomor HP donatur, jadi dikatakan terus terang sebelum ditekan. */
@Composable
fun DialogSetujui(p: PengajuanDto, permintaanLain: Int, onTutup: () -> Unit, onSetuju: () -> Unit) {
    SempatDialog(
        illustrationRes = R.drawable.ilustrasi_konfirmasi_data,
        title = "Berikan ke ${p.namaPenerima}?",
        message = "Alamat dan nomor HP-mu akan terlihat olehnya, supaya bisa datang mengambil." +
            if (permintaanLain > 0) " $permintaanLain permintaan lain otomatis tidak disetujui." else "",
        secondaryText = "Pikir dulu",
        primaryText = "Ya, setujui",
        onPrimary = onSetuju,
        onDismiss = onTutup,
    )
}

@Composable
private fun DialogWaktuAmbil(onTutup: () -> Unit, onPilih: (Instant) -> Unit) {
    val context = LocalContext.current
    KotakDialog(onTutup) {
        Text("Bisa diambil sampai kapan?", style = Heading3)
        Text("Yang sudah meminta akan diberi tahu jam barunya. Pastikan pangannya masih layak sampai saat itu.", style = Body)
        listOf(2L, 4L, 8L).forEach { jam -> SecondaryButton("$jam jam dari sekarang", { onPilih(Instant.now().plus(Duration.ofHours(jam))) }) }
        SecondaryButton("Pilih jam sendiri", { pilihJamAmbil(context, onPilih) }, ikon = Icons.Outlined.Schedule)
        TautanTeks("Tidak jadi", onTutup)
    }
}

@Composable
private fun OrangMeminta(p: PengajuanDto) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FotoOrang(p.fotoPenerima, p.namaPenerima, ukuran = 56.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(p.namaPenerima, style = Title)
            Text(
                listOfNotNull(p.jumlahOrang?.let { "Untuk $it orang" }, p.wilayahPenerima.ifBlank { null }).joinToString(", "),
                style = Caption,
            )
            if (p.ktpTerisi) Text("Data KTP terisi", style = Caption)
        }
        p.jarakKm?.let { LabelStatus(tulisJarak(it), NadaLabel.HIJAU) }
    }
}
