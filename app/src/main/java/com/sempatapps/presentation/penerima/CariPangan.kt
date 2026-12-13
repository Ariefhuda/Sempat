package com.sempatapps.presentation.penerima

import androidx.compose.runtime.remember
import com.sempatapps.domain.model.waktuServer
import com.sempatapps.domain.model.pilihanKapan
import java.time.Instant
import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.designsystem.component.PesanDialog
import com.sempatapps.core.designsystem.component.kerangkaDetail
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.LatarLembut
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.BarisInfo
import com.sempatapps.core.designsystem.component.FotoOrang
import com.sempatapps.core.designsystem.component.FotoPangan
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.NadaLabel
import com.sempatapps.core.designsystem.component.PenandaPeta
import com.sempatapps.core.designsystem.component.PesanKosong
import com.sempatapps.core.designsystem.component.Peta3D
import com.sempatapps.core.designsystem.component.PilihanPil
import com.sempatapps.core.designsystem.component.PilihanRadius
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.core.designsystem.component.SempatTextField
import com.sempatapps.core.designsystem.component.kalauSiap
import com.sempatapps.data.location.Koordinat
import com.sempatapps.data.location.LokasiPengguna
import com.sempatapps.data.location.PencariTitik
import com.sempatapps.data.remote.DonasiDto
import com.sempatapps.data.repository.Muat
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.isiAtauNull
import com.sempatapps.data.repository.muat
import com.sempatapps.data.repository.pesanPengguna
import com.sempatapps.domain.model.Kategori
import com.sempatapps.domain.model.sisaWaktuMendesak
import com.sempatapps.domain.model.tulisJarak
import com.sempatapps.domain.model.tulisWaktu
import com.sempatapps.navigation.PanganRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Jenis yang ditekan di Beranda, dibawa ke tab Cari. */
@Singleton
class SaringanCari @Inject constructor() {
    val kategori = MutableStateFlow<Kategori?>(null)
}

@HiltViewModel
class CariViewModel @Inject constructor(
    private val repository: SempatRepository,
    private val lokasi: LokasiPengguna,
    private val pencari: PencariTitik,
    private val saringan: SaringanCari,
) : ViewModel() {
    val radiusKm = lokasi.radiusKm.stateIn(viewModelScope, SharingStarted.Eagerly, 3)
    val titik = pencari.terakhir
    val kategori = saringan.kategori.asStateFlow()

    private val _daftar = MutableStateFlow<Muat<List<DonasiDto>>>(Muat.Memuat)
    val daftar = _daftar.asStateFlow()
    private var muatan: Job? = null

    fun muatUlang() {
        muatan?.cancel()
        muatan = viewModelScope.launch {
            val t = runCatching { pencari.perbarui() }.getOrNull()?.titik
            val km = lokasi.radiusKm.first()
            _daftar.muat { repository.pakai { donasiTerdekat(it, t?.latitude, t?.longitude, km) } }
        }
    }

    fun pilihRadius(km: Int) {
        viewModelScope.launch {
            lokasi.ubahRadius(km)
            muatUlang()
        }
    }

    fun pilihKategori(k: Kategori?) {
        saringan.kategori.value = k
    }
}

@Composable
fun CariScreen(onPangan: (String) -> Unit, onPeta: () -> Unit, viewModel: CariViewModel = hiltViewModel()) {
    val daftar by viewModel.daftar.collectAsStateWithLifecycle()
    val radius by viewModel.radiusKm.collectAsStateWithLifecycle()
    val titik by viewModel.titik.collectAsStateWithLifecycle()
    val kategori by viewModel.kategori.collectAsStateWithLifecycle()
    var teks by rememberSaveable { mutableStateOf("") }
    var segeraHabis by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.muatUlang() } }

    LayarSempat("Cari pangan", onKembali = null, onMuatUlang = viewModel::muatUlang) {
        item(key = "cari") {
            SempatTextField(teks, { teks = it }, "Cari nama pangan")
        }
        item(key = "jarak") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Jarak dari ${titik?.nama?.replaceFirst("Lokasimu", "lokasimu") ?: "lokasimu"}", style = BodyBold, color = Ink)
                PilihanRadius(LokasiPengguna.PILIHAN_RADIUS, radius, viewModel::pilihRadius)
            }
        }
        item(key = "jenis") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { PilihanPil("Semua jenis", kategori == null, { viewModel.pilihKategori(null) }) }
                items(Kategori.entries) { k -> PilihanPil(k.nama, kategori == k, { viewModel.pilihKategori(k) }) }
            }
        }
        item(key = "peta") { SecondaryButton("Lihat di peta", onPeta, ikon = Icons.Outlined.Map) }
        kalauSiap(daftar, viewModel::muatUlang) { semua ->
            val cocok = semua
                .filter { teks.isBlank() || it.nama.contains(teks.trim(), ignoreCase = true) }
                .filter { kategori == null || Kategori.dari(it.kategori) == kategori }
                .let { l -> if (segeraHabis) l.sortedBy { it.batasAmbil } else l.sortedBy { it.jarakKm ?: 0.0 } }
            item(key = "jumlah") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${cocok.size} pangan", style = Heading3, modifier = Modifier.weight(1f))
                    PilihanPil("Terdekat", !segeraHabis, { segeraHabis = false })
                    PilihanPil("Segera habis", segeraHabis, { segeraHabis = true })
                }
            }
            if (cocok.isEmpty()) {
                item {
                    val saringanAktif = teks.isNotBlank() || kategori != null
                    PesanKosong(
                        if (saringanAktif) "Tidak ada yang cocok" else "Belum ada pangan dalam $radius km",
                        if (saringanAktif) "Coba kata lain atau pilih semua jenis." else "Coba jarak yang lebih jauh, atau kembali lagi nanti.",
                        tombol = if (saringanAktif) "Hapus saringan" else if (radius < 10) "Cari sampai 10 km" else null,
                        onTombol = {
                            if (saringanAktif) {
                                teks = ""
                                viewModel.pilihKategori(null)
                            } else {
                                viewModel.pilihRadius(10)
                            }
                        },
                    )
                }
            }
            items(cocok, key = { it.id }) { d -> KartuPanganTersedia(d) { onPangan(d.id) } }
        }
    }
}

// ---------- Rincian pangan dan meminta ----------

data class IsiPangan(val donasi: DonasiDto, /** Permintaanku yang masih berjalan untuk pangan ini. */ val permintaanId: String?)

@HiltViewModel
class PanganViewModel @Inject constructor(
    simpanan: SavedStateHandle,
    private val repository: SempatRepository,
    private val pencari: PencariTitik,
) : ViewModel() {
    private val id = simpanan.toRoute<PanganRoute>().id
    val titik = pencari.terakhir

    private val _isi = MutableStateFlow<Muat<IsiPangan>>(Muat.Memuat)
    val isi = _isi.asStateFlow()
    private val _mengirim = MutableStateFlow(false)
    val mengirim = _mengirim.asStateFlow()
    private val _galat = MutableStateFlow<String?>(null)
    val galat = _galat.asStateFlow()

    fun muatUlang() {
        viewModelScope.launch {
            _isi.muat {
                repository.pakai { t ->
                    val punyaku = permintaanSaya(t).firstOrNull { it.donasiId == id && it.status in listOf("MENUNGGU", "DISETUJUI", "DITERIMA") }
                    IsiPangan(donasi(t, id), punyaku?.id)
                }
            }
        }
    }

    fun minta(pesan: String, selesai: (String) -> Unit) {
        if (_mengirim.value) return
        _mengirim.value = true
        viewModelScope.launch {
            try {
                selesai(repository.pakai { mintaPangan(it, id, pesan.trim()) }.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _galat.value = e.pesanPengguna()
                muatUlang()
            } finally {
                _mengirim.value = false
            }
        }
    }

    fun galatDitampilkan() {
        _galat.value = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanganScreen(onKembali: () -> Unit, onPengambilan: (String) -> Unit, onLapor: (String) -> Unit, viewModel: PanganViewModel = hiltViewModel()) {
    val isi by viewModel.isi.collectAsStateWithLifecycle()
    val mengirim by viewModel.mengirim.collectAsStateWithLifecycle()
    val galat by viewModel.galat.collectAsStateWithLifecycle()
    var meminta by rememberSaveable { mutableStateOf(false) }
    var terkirim by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { viewModel.muatUlang() }
    val s = isi.isiAtauNull

    LayarSempat(
        "Detail pangan",
        onKembali,
        bawah = when {
            s == null -> null
            s.permintaanId != null -> ({ PrimaryButton("Lihat permintaanku", { onPengambilan(s.permintaanId) }) })
            s.donasi.status == "TERSEDIA" -> ({
                PrimaryButton("Minta pangan ini", { meminta = true })
                Text("Gratis. Donatur akan menjawab permintaanmu.", style = Caption)
            })
            else -> ({ Text("Pangan ini sudah tidak tersedia.", style = BodyBold) })
        },
    ) {
        kalauSiap(isi, viewModel::muatUlang, kerangka = { kerangkaDetail() }) { (d, _) ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FotoPangan(d.fotoUrl, d.kategori, Modifier.fillMaxWidth().height(if (d.fotoUrl == null) 120.dp else 220.dp))
                    Text(d.nama, style = Heading3)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        d.jarakKm?.let { LabelStatus("${tulisJarak(it)} darimu") }
                        sisaWaktuMendesak(d.batasAmbil)?.let { LabelStatus(it, NadaLabel.HANGAT) }
                    }
                }
            }
            item {
                Kartu {
                    BarisInfo(Icons.Outlined.Schedule, "Ambil sebelum ${tulisWaktu(d.batasAmbil)}", keterangan = "${d.jumlah}, ${d.kategori}")
                    BarisInfo(Icons.Outlined.Place, d.alamatAmbil, keterangan = if (d.lokasiTepat) null else "Alamat lengkap muncul setelah disetujui")
                    if (d.catatan.isNotBlank()) Text(d.catatan, style = Body)
                }
            }
            item {
                Kartu {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FotoOrang(d.fotoDonatur, d.namaDonatur, ukuran = 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.namaDonatur, style = Title)
                            Text("Donatur", style = Caption)
                        }
                    }
                    val titik = Koordinat(d.latitude, d.longitude)
                    Peta3D(
                        pusat = titik,
                        zoomAwal = 15.6,
                        penanda = listOf(PenandaPeta(d.donaturId, d.namaDonatur, titik, d.fotoDonatur)),
                        bisaDigeser = false,
                        modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp)),
                    )
                    if (!d.lokasiTepat) Text("Letak di peta hanya perkiraan.", style = Caption)
                }
            }
            item {
                Kartu(warna = LatarLembut, garis = null) {
                    BarisInfo(Icons.Outlined.Shield, "Periksa sebelum makan", keterangan = "Cium baunya dan lihat kondisinya saat mengambil. Kalau ragu, jangan dimakan.")
                }
            }
            item { TautanTeks("Ada yang aneh? Laporkan pangan ini", { onLapor(d.id) }) }
        }
    }

    galat?.let { PesanDialog(it, viewModel::galatDitampilkan) }

    if (meminta) {
        ModalBottomSheet(onDismissRequest = { meminta = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Canvas) {
            FormMinta(mengirim, waktuServer(s?.donasi?.batasAmbil.orEmpty())) { pesan ->
                viewModel.minta(pesan) { id ->
                    meminta = false
                    terkirim = id
                    viewModel.muatUlang()
                }
            }
        }
    }
    terkirim?.let { id ->
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_berhasil,
            title = "Permintaan terkirim",
            message = "Kami kabari begitu donatur menjawab. Kamu juga bisa melihatnya di tab Bantuan.",
            primaryText = "Lihat permintaanku",
            onPrimary = {
                terkirim = null
                onPengambilan(id)
            },
            onDismiss = { terkirim = null },
        )
    }
}

@Composable
private fun FormMinta(mengirim: Boolean, batas: Instant?, onKirim: (String) -> Unit) {
    val pilihan = remember(batas) { pilihanKapan(batas ?: Instant.now()) }
    var kapan by rememberSaveable { mutableStateOf(pilihan.first()) }
    var pesan by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().imePadding().padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Minta pangan ini", style = Heading3)
        Text("Kira-kira kapan kamu ambil?", style = BodyBold, color = Ink)
        batas?.let { Text("Pangan ini bisa diambil sampai ${tulisWaktu(it)}.", style = Body) }
        pilihan.chunked(2).forEach { baris ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                baris.forEach { k -> PilihanPil(k, kapan == k, { kapan = k }, Modifier.weight(1f)) }
                if (baris.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text("Pesan untuk donatur (boleh kosong)", style = BodyBold, color = Ink)
        SempatTextField(
            pesan,
            { pesan = it.take(300) },
            "Contoh: untuk 4 orang di rumah",
            singleLine = false,
            minHeight = 92.dp,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        PrimaryButton(
            if (mengirim) "Mengirim…" else "Kirim permintaan",
            { onKirim(listOfNotNull("Saya bisa ambil ${kapan.lowercase()}.", pesan.trim().ifBlank { null }).joinToString(" ")) },
            enabled = !mengirim,
        )
    }
}
