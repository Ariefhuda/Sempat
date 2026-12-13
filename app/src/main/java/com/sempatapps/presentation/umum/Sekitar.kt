package com.sempatapps.presentation.umum

import com.sempatapps.core.designsystem.component.LocalRuangNavbar
import com.sempatapps.core.designsystem.component.kerangkaOrang
import com.sempatapps.core.designsystem.component.AlasStatus
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.Heading2
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.BackButton
import com.sempatapps.core.designsystem.component.FotoOrang
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.KartuPangan
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.NadaLabel
import com.sempatapps.core.designsystem.component.PenandaPeta
import com.sempatapps.core.designsystem.component.PesanKosong
import com.sempatapps.core.designsystem.component.Peta3D
import com.sempatapps.core.designsystem.component.PilihanRadius
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.PusatMedan
import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.designsystem.component.WarnaPenanda
import com.sempatapps.core.designsystem.component.ZOOM_DEKAT
import com.sempatapps.core.designsystem.component.kalauSiap
import com.sempatapps.core.designsystem.component.rememberKendaliPeta
import com.sempatapps.core.designsystem.component.zoomUntukJarak
import com.sempatapps.core.designsystem.component.zoomUntukRadius
import com.sempatapps.core.util.bukaPengaturanApp
import com.sempatapps.core.util.bukaPengaturanLokasi
import com.sempatapps.core.util.rememberMintaLokasi
import com.sempatapps.data.location.Koordinat
import com.sempatapps.data.location.LokasiPengguna
import com.sempatapps.data.location.PencariTitik
import com.sempatapps.data.location.TitikCari
import com.sempatapps.data.location.jarakMeter
import com.sempatapps.data.remote.DonasiDto
import com.sempatapps.data.remote.OrangSekitarDto
import com.sempatapps.data.repository.Muat
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.isiAtauNull
import com.sempatapps.data.repository.muat
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.domain.model.tulisJarak
import com.sempatapps.domain.model.tulisWaktu
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class StatusLokasi { MENCARI, SIAP, TANPA_IZIN, GPS_MATI }

/** Yang tampil di sekitar: donatur melihat penerima yang butuh, penerima melihat donatur yang berbagi. */
data class IsiSekitar(val orang: List<OrangSekitarDto>, val pangan: List<DonasiDto>)

@HiltViewModel
class SekitarViewModel @Inject constructor(
    private val repository: SempatRepository,
    private val lokasi: LokasiPengguna,
    private val pencari: PencariTitik,
) : ViewModel() {

    val radiusKm = lokasi.radiusKm.stateIn(viewModelScope, SharingStarted.Eagerly, 5)

    private val _pusat = MutableStateFlow<TitikCari?>(null)
    val pusat = _pusat.asStateFlow()

    /** Posisi HP yang terus diperbarui selama peta terbuka. */
    private val _posisi = MutableStateFlow<Koordinat?>(null)
    val posisi = _posisi.asStateFlow()

    private val _status = MutableStateFlow(StatusLokasi.MENCARI)
    val status = _status.asStateFlow()

    private val _isi = MutableStateFlow<Muat<IsiSekitar>>(Muat.Memuat)
    val isi = _isi.asStateFlow()

    private var muatan: Job? = null
    private var titikTermuat: Koordinat? = null

    /** Cari posisi, lalu ikuti selama layar terbuka. Berhenti sendiri waktu layarnya ditutup (hemat baterai). */
    suspend fun ikuti(peran: HomeRole) {
        _status.value = when {
            !lokasi.adaIzin() -> StatusLokasi.TANPA_IZIN
            !lokasi.gpsNyala() -> StatusLokasi.GPS_MATI
            else -> StatusLokasi.MENCARI
        }
        val titik = runCatching { pencari.perbarui() }.getOrNull()
        _pusat.value = titik
        if (titik?.dariGps == true) {
            _posisi.value = titik.titik
            _status.value = StatusLokasi.SIAP
        }
        muatUlang(peran)
        if (!lokasi.adaIzin()) return
        lokasi.ikuti().collect { baru ->
            _posisi.value = baru
            _status.value = StatusLokasi.SIAP
            val belumGps = _pusat.value?.dariGps != true
            if (belumGps && lokasi.pakaiGps.first()) {
                _pusat.value = runCatching { pencari.perbarui() }.getOrNull() ?: TitikCari(baru, "Lokasimu sekarang", true)
                muatUlang(peran)
            } else if (!belumGps) {
                pencari.catatPosisi(baru)
                val lama = titikTermuat
                // Daftar baru dimuat lagi setelah pindah cukup jauh, bukan setiap langkah kaki.
                if (lama == null || jarakMeter(lama, baru) > 300) {
                    _pusat.value = _pusat.value?.copy(titik = baru)
                    muatUlang(peran)
                }
            }
        }
    }

    fun muatUlang(peran: HomeRole) {
        muatan?.cancel()
        muatan = viewModelScope.launch {
            val titik = _pusat.value?.titik
            val km = lokasi.radiusKm.first()
            titikTermuat = titik
            _isi.muat {
                repository.pakai { token ->
                    IsiSekitar(
                        orang = orangSekitar(token, titik?.latitude, titik?.longitude, km),
                        pangan = if (peran == HomeRole.RECIPIENT) donasiTerdekat(token, titik?.latitude, titik?.longitude, km) else emptyList(),
                    )
                }
            }
        }
    }

    fun pilihRadius(km: Int, peran: HomeRole) {
        viewModelScope.launch {
            lokasi.ubahRadius(km)
            muatUlang(peran)
        }
    }

    fun pakaiGps() {
        viewModelScope.launch { lokasi.ubahPakaiGps(true) }
    }
}

/**
 * Peta 3D berisi orang di sekitar dengan foto profilnya. Panel bawah bisa ditarik ke atas
 * untuk melihat daftarnya, jadi yang tidak terbiasa dengan peta tetap bisa memilih dari daftar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SekitarScreen(
    peran: HomeRole,
    onKembali: (() -> Unit)?,
    onBagikan: () -> Unit,
    onBukaPangan: (String) -> Unit,
    viewModel: SekitarViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val radius by viewModel.radiusKm.collectAsStateWithLifecycle()
    val pusat by viewModel.pusat.collectAsStateWithLifecycle()
    val posisi by viewModel.posisi.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val isi by viewModel.isi.collectAsStateWithLifecycle()
    val kendali = rememberKendaliPeta()
    var terpilih by rememberSaveable { mutableStateOf<String?>(null) }
    var ulang by remember { mutableStateOf(0) }
    var sudahMinta by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    val mintaLokasi = rememberMintaLokasi { boleh -> if (boleh) ulang++ }
    LaunchedEffect(Unit) {
        if (!sudahMinta) {
            sudahMinta = true
            mintaLokasi()
        }
    }
    LaunchedEffect(ulang, peran) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.ikuti(peran) }
    }

    val titikPusat = pusat?.titik
    val data = isi.isiAtauNull
    val orang = data?.orang.orEmpty()
    val orangTerpilih = orang.firstOrNull { it.id == terpilih }
    // Begitu lokasinya ketemu, peta terbang ke sana, cukup jauh untuk memuat beberapa orang terdekat.
    var zoomBuka by remember { mutableStateOf(ZOOM_DEKAT) }
    LaunchedEffect(titikPusat != null, pusat?.dariGps, kendali.siap, data != null) {
        if (titikPusat == null || terpilih != null) return@LaunchedEffect
        val jauh = orang.map { it.jarakKm }.sorted().take(3).lastOrNull()
        zoomBuka = if (jauh == null) ZOOM_DEKAT else zoomUntukJarak(jauh * 1_000).coerceIn(14.8, ZOOM_DEKAT)
        kendali.ikuti(titikPusat, zoomBuka)
    }

    val penanda = remember(data) {
        orang.map {
            PenandaPeta(it.id, it.nama, Koordinat(it.latitude, it.longitude), it.fotoUrl, if (peran == HomeRole.DONOR) WarnaPenanda.JINGGA else WarnaPenanda.HIJAU)
        }
    }
    val pilihJarak: (Int) -> Unit = { km ->
        viewModel.pilihRadius(km, peran)
        // Mundur sampai seluruh lingkaran jangkauannya kelihatan.
        titikPusat?.let { kendali.ikuti(it, zoomUntukRadius(km)) }
    }
    val pilih: (String) -> Unit = { id ->
        terpilih = id
        orang.firstOrNull { it.id == id }?.let { kendali.ke(Koordinat(it.latitude, it.longitude)) }
    }

    // Panelnya sampai ke tepi bawah layar, di belakang navbar yang melayang.
    val ruangNavbar = LocalRuangNavbar.current
    val tinggiPanel = TINGGI_PANEL + ruangNavbar
    BottomSheetScaffold(
        modifier = if (ruangNavbar > 0.dp) Modifier else Modifier.navigationBarsPadding(),
        scaffoldState = rememberBottomSheetScaffoldState(),
        sheetPeekHeight = tinggiPanel,
        sheetContainerColor = Canvas,
        sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Canvas,
        sheetContent = {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(min = tinggiPanel),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = if (ruangNavbar > 0.dp) ruangNavbar + 12.dp else 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (orangTerpilih != null) {
                    item(key = "terpilih") {
                        DetailOrang(
                            orang = orangTerpilih,
                            peran = peran,
                            onTutup = {
                                terpilih = null
                                titikPusat?.let { kendali.ikuti(it, zoomBuka) }
                            },
                            onBagikan = onBagikan,
                        )
                    }
                    items(data?.pangan.orEmpty().filter { it.donaturId == orangTerpilih.id }, key = { it.id }) { d ->
                        KartuPangan(d.nama, "${d.jumlah}, ambil sebelum ${tulisWaktu(d.batasAmbil)}", d.fotoUrl, d.kategori, { onBukaPangan(d.id) })
                    }
                } else {
                    item(key = "jarak") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Jarak dari ${pusat?.nama?.replaceFirst("Lokasimu", "lokasimu") ?: "lokasimu"}", style = BodyBold, color = Ink)
                            PilihanRadius(LokasiPengguna.PILIHAN_RADIUS, radius, pilihJarak)
                        }
                    }
                    kalauSiap(isi, { viewModel.muatUlang(peran) }, kerangka = { kerangkaOrang(jumlah = 2, judul = true) }) { s ->
                        item(key = "jumlah") {
                            Text(
                                if (peran == HomeRole.DONOR) "${s.orang.size} yang butuh pangan" else "${s.orang.size} donatur berbagi",
                                style = Heading3,
                            )
                        }
                        if (s.orang.isEmpty()) {
                            val lebihJauh = LokasiPengguna.PILIHAN_RADIUS.firstOrNull { it > radius }
                            item(key = "kosong") {
                                PesanKosong(
                                    "Belum ada dalam $radius km",
                                    if (peran == HomeRole.DONOR) "Kamu tetap bisa membagikan pangan; penerima akan diberi tahu." else "Kamu juga bisa menulis kebutuhanmu supaya donatur melihatnya.",
                                    tombol = lebihJauh?.let { "Cari sampai $it km" },
                                    onTombol = { lebihJauh?.let(pilihJarak) },
                                )
                            }
                        }
                        items(s.orang, key = { it.id }) { o -> KartuOrang(o) { pilih(o.id) } }
                        item(key = "catatan") {
                            Text("Letak di peta hanya perkiraan. Alamat lengkap baru terlihat setelah permintaan disetujui.", style = Caption)
                        }
                    }
                }
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            Peta3D(
                pusat = titikPusat ?: PusatMedan,
                kendali = kendali,
                zoomAwal = 15.0,
                penanda = penanda,
                terpilih = terpilih,
                lokasiSaya = posisi,
                radiusKm = radius.takeIf { titikPusat != null },
                ruangBawah = tinggiPanel,
                onPenandaKlik = { pilih(it.id) },
                modifier = Modifier.fillMaxSize(),
            )
            AlasStatus()
            Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onKembali != null) {
                        BackButton(onKembali)
                        Spacer(Modifier.width(12.dp))
                    }
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.94f), shadowElevation = 2.dp) {
                        Text("Sekitar", style = Heading2, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
                    }
                }
                when (status) {
                    StatusLokasi.TANPA_IZIN -> AjakanLokasi("Peta belum tahu kamu di mana.", "Izinkan lokasi") {
                        viewModel.pakaiGps()
                        if (sudahMinta && context.izinDitolakPermanen()) bukaPengaturanApp(context) else mintaLokasi()
                    }
                    StatusLokasi.GPS_MATI -> AjakanLokasi("Lokasi di HP-mu sedang mati.", "Nyalakan") { bukaPengaturanLokasi(context) }
                    StatusLokasi.MENCARI -> AjakanLokasi("Mencari lokasimu…", null) {}
                    StatusLokasi.SIAP -> Unit
                }
            }
            TombolLokasiSaya(
                aktif = kendali.mengikuti && posisi != null,
                onClick = {
                    terpilih = null
                    viewModel.pakaiGps()
                    val p = posisi
                    if (p != null) kendali.ikuti(p) else mintaLokasi()
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = tinggiPanel + 40.dp),
            )
        }
    }
}

private val TINGGI_PANEL = 300.dp

private fun android.content.Context.izinDitolakPermanen(): Boolean {
    var c: android.content.Context = this
    while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
    val activity = c as? android.app.Activity ?: return false
    return LokasiPengguna.IZIN.none { androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
}

@Composable
fun TombolLokasiSaya(aktif: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (aktif) PrimaryDark else Color.White,
        contentColor = if (aktif) Color.White else PrimaryDark,
        shadowElevation = 4.dp,
        modifier = modifier,
    ) {
        Row(Modifier.padding(horizontal = 16.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("Lokasiku", style = BodyBold, color = if (aktif) Color.White else PrimaryDark)
        }
    }
}

@Composable
private fun AjakanLokasi(teks: String, tombol: String?, onTombol: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 3.dp) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (tombol == null) Icons.Default.MyLocation else Icons.Outlined.LocationOff, contentDescription = null, tint = PrimaryDark)
            Spacer(Modifier.width(10.dp))
            Text(teks, style = Body, modifier = Modifier.weight(1f))
            if (tombol != null) TautanTeks(tombol, onTombol)
        }
    }
}

@Composable
private fun KartuOrang(orang: OrangSekitarDto, onClick: () -> Unit) {
    Kartu(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FotoOrang(orang.fotoUrl, orang.nama)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(orang.nama, style = Title)
                Text(orang.ringkas, style = Caption)
            }
            LabelStatus(tulisJarak(orang.jarakKm))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = PrimaryDark)
        }
    }
}

@Composable
private fun DetailOrang(orang: OrangSekitarDto, peran: HomeRole, onTutup: () -> Unit, onBagikan: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FotoOrang(orang.fotoUrl, orang.nama, ukuran = 68.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(orang.nama, style = Heading3)
                Text(orang.wilayah, style = Caption)
            }
            LabelStatus(tulisJarak(orang.jarakKm))
        }
        if (peran == HomeRole.DONOR) {
            LabelStatus("Butuh ${orang.ringkas}", NadaLabel.HANGAT)
            if (orang.keterangan.isNotBlank()) Text("“${orang.keterangan}”", style = Body)
            PrimaryButton("Bagikan pangan", onBagikan, ikon = Icons.Outlined.VolunteerActivism)
            Text("${orang.nama} dan penerima lain di dekatmu akan diberi tahu, lalu bisa meminta.", style = Caption)
            TautanTeks("Kembali ke daftar", onTutup)
        } else {
            TautanTeks("Kembali ke daftar", onTutup)
            Text("Pangan yang sedang dibagikan", style = BodyBold, color = Ink)
        }
    }
}
