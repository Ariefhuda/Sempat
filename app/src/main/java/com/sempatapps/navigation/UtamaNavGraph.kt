package com.sempatapps.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.component.ItemNavbar
import com.sempatapps.core.designsystem.component.SempatBottomBar
import com.sempatapps.data.local.SessionStore
import com.sempatapps.data.location.Koordinat
import com.sempatapps.data.remote.LokasiDto
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.domain.model.tulisBerat
import com.sempatapps.presentation.akun.AkunViewModel
import com.sempatapps.presentation.donatur.BagikanScreen
import com.sempatapps.presentation.donatur.BagikanViewModel
import com.sempatapps.presentation.donatur.BerandaDonaturScreen
import com.sempatapps.presentation.donatur.DonasiScreen
import com.sempatapps.presentation.donatur.PanganSayaScreen
import com.sempatapps.presentation.penerima.BantuanScreen
import com.sempatapps.presentation.penerima.BerandaPenerimaScreen
import com.sempatapps.presentation.penerima.CariScreen
import com.sempatapps.presentation.penerima.KebutuhanScreen
import com.sempatapps.presentation.penerima.PanganScreen
import com.sempatapps.presentation.penerima.SaringanCari
import com.sempatapps.presentation.umum.ChatScreen
import com.sempatapps.presentation.umum.DaftarChatScreen
import com.sempatapps.presentation.umum.NotifikasiScreen
import com.sempatapps.presentation.umum.PengambilanScreen
import com.sempatapps.presentation.umum.PertanyaanUmumScreen
import com.sempatapps.presentation.umum.PilihTitikScreen
import com.sempatapps.presentation.umum.ProfilScreen
import com.sempatapps.presentation.umum.SekitarScreen
import com.sempatapps.push.PendaftarPush
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UtamaViewModel @Inject constructor(
    private val repository: SempatRepository,
    private val sessions: SessionStore,
    private val push: PendaftarPush,
    val saringanCari: SaringanCari,
) : ViewModel() {
    private val _ringkasan = MutableStateFlow<String?>(null)
    val ringkasan = _ringkasan.asStateFlow()

    private val _sesiHabis = MutableStateFlow(false)
    val sesiHabis = _sesiHabis.asStateFlow()

    init {
        viewModelScope.launch { push.daftarkan() }
        viewModelScope.launch {
            repository.sesiBerakhir.collect {
                sessions.hapus()
                _sesiHabis.value = true
            }
        }
    }

    fun muatRingkasan() {
        viewModelScope.launch {
            runCatching { repository.pakai { ringkasanDonatur(it) } }.onSuccess {
                _ringkasan.value = "${tulisBerat(it.totalBeratGram)} dari ${it.jumlahSelesai} kali berbagi"
            }
        }
    }
}

private data class Tab(val rute: Any, val item: ItemNavbar)

private val TAB_DONATUR = listOf(
    Tab(BerandaRoute, ItemNavbar(Icons.Outlined.Home, "Beranda")),
    Tab(SekitarRoute, ItemNavbar(Icons.Outlined.Map, "Sekitar")),
    Tab(PanganSayaRoute, ItemNavbar(Icons.Outlined.ShoppingBag, "Pangan")),
    Tab(ProfilRoute, ItemNavbar(Icons.Outlined.Person, "Profil")),
)

private val TAB_PENERIMA = listOf(
    Tab(BerandaRoute, ItemNavbar(Icons.Outlined.Home, "Beranda")),
    Tab(CariRoute, ItemNavbar(Icons.Outlined.Search, "Cari")),
    Tab(BantuanRoute, ItemNavbar(Icons.AutoMirrored.Outlined.ListAlt, "Bantuan")),
    Tab(ProfilRoute, ItemNavbar(Icons.Outlined.Person, "Profil")),
)

/**
 * Isi app setelah masuk. Donatur dan penerima memakai kerangka yang sama; yang berbeda hanya
 * isi navbar dan layar utamanya.
 *
 * @param tujuan layar dari notifikasi yang ditekan, mis. "chat:<id>".
 */
@Composable
fun SempatUtama(peran: HomeRole, tujuan: String?, onTujuanDibuka: () -> Unit, onKeluar: () -> Unit) {
    val nav = rememberNavController()
    val akun: AkunViewModel = hiltViewModel()
    val utama: UtamaViewModel = hiltViewModel()
    val nama by akun.nama.collectAsStateWithLifecycle()
    val ringkasan by utama.ringkasan.collectAsStateWithLifecycle()
    val sesiHabis by utama.sesiHabis.collectAsStateWithLifecycle()
    val donatur = peran == HomeRole.DONOR
    val tab = if (donatur) TAB_DONATUR else TAB_PENERIMA
    val entri by nav.currentBackStackEntryAsState()
    val tabAktif = tab.indexOfFirst { t -> entri?.destination?.hasRoute(t.rute::class) == true }

    MintaIzinNotifikasi()
    LaunchedEffect(sesiHabis) { if (sesiHabis) onKeluar() }
    LaunchedEffect(tujuan, entri != null) {
        if (tujuan != null && entri != null) {
            nav.bukaTujuan(tujuan, peran)
            onTujuanDibuka()
        }
    }

    val keTab: (Any) -> Unit = { nav.bukaTab(it) }
    val kembali: () -> Unit = { nav.popBackStack() }

    // Di layar utama, jarak untuk tombol navigasi HP sudah diurus navbar.
    val sisaBawah = Modifier.consumeWindowInsets(if (tabAktif >= 0) WindowInsets.navigationBars else WindowInsets(0, 0, 0, 0))
    Column(Modifier.fillMaxSize().background(Canvas)) {
        NavHost(nav, startDestination = BerandaRoute, modifier = Modifier.weight(1f).then(sisaBawah)) {
            composable<BerandaRoute> {
                if (donatur) {
                    BerandaDonaturScreen(
                        nama = nama,
                        onBagikan = { nav.navigate(BagikanGraph) },
                        onSekitar = { keTab(SekitarRoute) },
                        onPangan = { keTab(PanganSayaRoute) },
                        onDonasi = { nav.navigate(DonasiRoute(it)) },
                        onNotifikasi = { nav.navigate(NotifikasiRoute) },
                        onUbahAlamat = { nav.navigate(UbahAlamatRoute) },
                    )
                } else {
                    BerandaPenerimaScreen(
                        nama = nama,
                        onPangan = { nav.navigate(PanganRoute(it)) },
                        onCari = {
                            utama.saringanCari.kategori.value = it
                            keTab(CariRoute)
                        },
                        onPeta = { nav.navigate(SekitarRoute) },
                        onPengambilan = { nav.navigate(PengambilanRoute(it)) },
                        onKebutuhan = { nav.navigate(KebutuhanRoute) },
                        onNotifikasi = { nav.navigate(NotifikasiRoute) },
                        onUbahAlamat = { nav.navigate(UbahAlamatRoute) },
                    )
                }
            }
            composable<SekitarRoute> {
                SekitarScreen(
                    peran = peran,
                    onKembali = kembali.takeIf { !donatur },
                    onBagikan = { nav.navigate(BagikanGraph) },
                    onBukaPangan = { nav.navigate(PanganRoute(it)) },
                )
            }
            composable<PanganSayaRoute> {
                PanganSayaScreen(onBagikan = { nav.navigate(BagikanGraph) }, onDonasi = { nav.navigate(DonasiRoute(it)) })
            }
            composable<CariRoute> {
                CariScreen(onPangan = { nav.navigate(PanganRoute(it)) }, onPeta = { nav.navigate(SekitarRoute) })
            }
            composable<BantuanRoute> {
                BantuanScreen(onCari = { keTab(CariRoute) }, onPengambilan = { nav.navigate(PengambilanRoute(it)) })
            }
            composable<ProfilRoute> {
                LaunchedEffect(Unit) { if (donatur) utama.muatRingkasan() }
                ProfilScreen(
                    peran = peran,
                    akun = akun,
                    ringkasan = ringkasan,
                    onUbahAlamat = { nav.navigate(UbahAlamatRoute) },
                    onChat = { nav.navigate(DaftarChatRoute) },
                    onPertanyaan = { nav.navigate(PertanyaanRoute) },
                    onKebutuhan = { nav.navigate(KebutuhanRoute) },
                    onKeluar = onKeluar,
                )
            }

            composable<DonasiRoute> { DonasiScreen(kembali, onPengambilan = { nav.navigate(PengambilanRoute(it)) }) }
            composable<PanganRoute> { PanganScreen(kembali, onPengambilan = { nav.navigate(PengambilanRoute(it)) }) }
            composable<PengambilanRoute> { PengambilanScreen(peran, kembali, onChat = { nav.navigate(ChatRoute(it)) }) }
            composable<KebutuhanRoute> { KebutuhanScreen(kembali) }
            composable<DaftarChatRoute> { DaftarChatScreen(kembali, onBuka = { nav.navigate(ChatRoute(it)) }) }
            composable<ChatRoute> { ChatScreen(kembali) }
            composable<NotifikasiRoute> { NotifikasiScreen(kembali, onBuka = { nav.bukaTujuan(it, peran) }) }
            composable<PertanyaanRoute> { PertanyaanUmumScreen(peran, kembali) }
            composable<UbahAlamatRoute> {
                val profil by akun.profil.collectAsStateWithLifecycle()
                PilihTitikScreen("Pilih alamatmu", awal = null, onKembali = kembali, onPilih = { pilihan ->
                    akun.ubahLokasi(LokasiDto(pilihan.titik.latitude, pilihan.titik.longitude, pilihan.alamat.teks, profil?.lokasi?.patokan.orEmpty()))
                    kembali()
                })
            }

            navigation<BagikanGraph>(startDestination = BagikanRoute) {
                composable<BagikanRoute> { e ->
                    BagikanScreen(
                        viewModel = e.bagikanViewModel(nav),
                        onKeluar = kembali,
                        onPilihTempat = { nav.navigate(BagikanTempatRoute) },
                        onTerkirim = { id -> nav.navigate(DonasiRoute(id)) { popUpTo(BagikanGraph) { inclusive = true } } },
                    )
                }
                composable<BagikanTempatRoute> { e ->
                    val vm = e.bagikanViewModel(nav)
                    val awal = remember { vm.isian.value.lokasi?.let { Koordinat(it.latitude, it.longitude) } }
                    PilihTitikScreen("Pilih tempat ambil", awal, kembali, onPilih = { pilihan ->
                        vm.ubah {
                            it.copy(lokasi = LokasiDto(pilihan.titik.latitude, pilihan.titik.longitude, pilihan.alamat.teks))
                        }
                        kembali()
                    })
                }
            }
        }
        // Navbar hanya di layar utama; di layar lain tempatnya dipakai tombol utama layar itu.
        if (tabAktif >= 0) {
            SempatBottomBar(tab.map { it.item }, tabAktif, onPilih = { keTab(tab[it].rute) })
        }
    }
}

@Composable
private fun NavBackStackEntry.bagikanViewModel(nav: NavController): BagikanViewModel {
    val induk = remember(this) { nav.getBackStackEntry<BagikanGraph>() }
    return hiltViewModel(induk)
}

/** Pindah tab: tiap tab ingat posisinya, dan tombol kembali dari tab mana pun menuju Beranda. */
private fun NavHostController.bukaTab(rute: Any) {
    navigate(rute) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Buka layar dari `tujuan` notifikasi: "donasi:<id>", "pengajuan:<id>", atau "chat:<id>". */
private fun NavHostController.bukaTujuan(tujuan: String, peran: HomeRole) {
    val id = tujuan.substringAfter(':', "").ifBlank { return }
    val rute: Any = when (tujuan.substringBefore(':')) {
        "donasi" -> if (peran == HomeRole.DONOR) DonasiRoute(id) else PanganRoute(id)
        "pengajuan" -> PengambilanRoute(id)
        "chat" -> ChatRoute(id)
        else -> return
    }
    navigate(rute) { launchSingleTop = true }
}

/** Android 13+ perlu izin untuk menampilkan notifikasi. Ditanyakan sekali setelah masuk. */
@Composable
private fun MintaIzinNotifikasi() {
    if (Build.VERSION.SDK_INT < 33) return
    var sudah by rememberSaveable { mutableStateOf(false) }
    val peluncur = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (!sudah) {
            sudah = true
            peluncur.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
