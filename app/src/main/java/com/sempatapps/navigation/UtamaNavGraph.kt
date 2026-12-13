package com.sempatapps.navigation

import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import com.sempatapps.core.designsystem.component.LocalRuangNavbar
import androidx.navigation.toRoute
import com.sempatapps.presentation.akun.HapusAkunScreen
import com.sempatapps.presentation.akun.GantiPasswordScreen
import com.sempatapps.presentation.umum.TitikTerpilih
import com.sempatapps.presentation.umum.JenisLapor
import com.sempatapps.presentation.umum.LaporScreen
import com.sempatapps.presentation.umum.AturanScreen
import com.sempatapps.presentation.umum.PilihanTempatCari
import com.sempatapps.presentation.umum.PitaTanpaInternet
import com.sempatapps.core.util.rememberAdaInternet
import com.sempatapps.core.designsystem.component.IsianDialog
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.R
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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

    /** Kenapa harus masuk lagi; null = sesinya masih berlaku. */
    private val _sesiHabis = MutableStateFlow<String?>(null)
    val sesiHabis = _sesiHabis.asStateFlow()

    init {
        viewModelScope.launch { push.daftarkan() }
        viewModelScope.launch {
            repository.sesiBerakhir.collect { sebab ->
                sessions.hapus()
                // Permintaan lain yang menyusul gagal karena sesinya sudah kosong; sebab yang pertama yang benar.
                _sesiHabis.compareAndSet(null, sebab)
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
    var pilihTempat by rememberSaveable { mutableStateOf(false) }
    val adaInternet by rememberAdaInternet()
    LaunchedEffect(tujuan, entri != null) {
        if (tujuan != null && entri != null) {
            nav.bukaTujuan(tujuan, peran)
            onTujuanDibuka()
        }
    }

    val keTab: (Any) -> Unit = { nav.bukaTab(it) }
    val kembali: () -> Unit = { nav.popBackStack() }
    val hubungi: () -> Unit = { nav.navigate(LaporRoute(JenisLapor.HUBUNGI)) }
    val laporOrang: (String) -> Unit = { nav.navigate(LaporRoute(JenisLapor.ORANG, it)) }

    // Navbar melayang di atas isi, jadi tingginya diukur lalu diberitahukan ke layar yang memakainya.
    var tinggiNavbar by remember { mutableStateOf(96.dp) }
    val kepadatan = LocalDensity.current
    val denganNavbar: @Composable (@Composable () -> Unit) -> Unit = { isi ->
        CompositionLocalProvider(LocalRuangNavbar provides tinggiNavbar, content = isi)
    }
    Box(Modifier.fillMaxSize().background(Canvas)) {
        NavHost(nav, startDestination = BerandaRoute, modifier = Modifier.fillMaxSize()) {
            composable<BerandaRoute> {
                denganNavbar {
                    if (donatur) {
                        BerandaDonaturScreen(
                            nama = nama,
                            onBagikan = { nav.navigate(BagikanGraph()) },
                            onSekitar = { keTab(SekitarRoute) },
                            onPangan = { keTab(PanganSayaRoute) },
                            onDonasi = { nav.navigate(DonasiRoute(it)) },
                            onNotifikasi = { nav.navigate(NotifikasiRoute) },
                            onChat = { nav.navigate(DaftarChatRoute) },
                            onPertanyaan = { nav.navigate(PertanyaanRoute) },
                            onUbahAlamat = { pilihTempat = true },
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
                            onChat = { nav.navigate(DaftarChatRoute) },
                            onPertanyaan = { nav.navigate(PertanyaanRoute) },
                            onUbahAlamat = { pilihTempat = true },
                        )
                    }
                }
            }
            composable<SekitarRoute> {
                // Tab untuk donatur, layar biasa untuk penerima.
                CompositionLocalProvider(LocalRuangNavbar provides if (donatur) tinggiNavbar else 0.dp) {
                    SekitarScreen(
                        peran = peran,
                        onKembali = kembali.takeIf { !donatur },
                        onBagikan = { nav.navigate(BagikanGraph()) },
                        onBukaPangan = { nav.navigate(PanganRoute(it)) },
                    )
                }
            }
            composable<PanganSayaRoute> {
                denganNavbar {
                    PanganSayaScreen(onBagikan = { nav.navigate(BagikanGraph()) }, onDonasi = { nav.navigate(DonasiRoute(it)) })
                }
            }
            composable<CariRoute> {
                denganNavbar {
                    CariScreen(onPangan = { nav.navigate(PanganRoute(it)) }, onPeta = { nav.navigate(SekitarRoute) })
                }
            }
            composable<BantuanRoute> {
                denganNavbar {
                    BantuanScreen(onCari = { keTab(CariRoute) }, onPengambilan = { nav.navigate(PengambilanRoute(it)) })
                }
            }
            composable<ProfilRoute> {
                denganNavbar {
                    LaunchedEffect(Unit) { if (donatur) utama.muatRingkasan() }
                    ProfilScreen(
                        peran = peran,
                        akun = akun,
                        ringkasan = ringkasan,
                        onUbahAlamat = { nav.navigate(UbahAlamatRoute()) },
                        onChat = { nav.navigate(DaftarChatRoute) },
                        onPertanyaan = { nav.navigate(PertanyaanRoute) },
                        onKebutuhan = { nav.navigate(KebutuhanRoute) },
                        onGantiPassword = { nav.navigate(GantiPasswordRoute) },
                        onHubungi = hubungi,
                        onAturan = { nav.navigate(AturanRoute) },
                        onHapusAkun = { nav.navigate(HapusAkunRoute) },
                        onKeluar = onKeluar,
                    )
                }
            }

            composable<DonasiRoute> {
                DonasiScreen(
                    kembali,
                    onPengambilan = { nav.navigate(PengambilanRoute(it)) },
                    onBagikanLagi = { nav.navigate(BagikanGraph(ulangDari = it)) },
                )
            }
            composable<PanganRoute> {
                PanganScreen(
                    kembali,
                    onPengambilan = { nav.navigate(PengambilanRoute(it)) },
                    onLapor = { nav.navigate(LaporRoute(JenisLapor.PANGAN, it)) },
                )
            }
            composable<PengambilanRoute> { PengambilanScreen(peran, kembali, onChat = { nav.navigate(ChatRoute(it)) }, onLapor = laporOrang) }
            composable<KebutuhanRoute> { KebutuhanScreen(kembali) }
            composable<DaftarChatRoute> { DaftarChatScreen(kembali, onBuka = { nav.navigate(ChatRoute(it)) }) }
            composable<ChatRoute> { ChatScreen(kembali, onLapor = laporOrang) }
            composable<NotifikasiRoute> { NotifikasiScreen(kembali, onBuka = { nav.bukaTujuan(it, peran) }) }
            composable<PertanyaanRoute> { PertanyaanUmumScreen(peran, kembali, hubungi) }
            composable<AturanRoute> { AturanScreen(kembali) }
            composable<LaporRoute> { e ->
                val rute = e.toRoute<LaporRoute>()
                LaporScreen(rute.jenis, rute.id, kembali)
            }
            composable<GantiPasswordRoute> { GantiPasswordScreen(kembali) }
            composable<HapusAkunRoute> {
                HapusAkunScreen(kembali, onTerhapus = { akun.keluar(onKeluar) }, onGantiPassword = { nav.navigate(GantiPasswordRoute) })
            }
            composable<UbahAlamatRoute> { e ->
                val untukMencari = e.toRoute<UbahAlamatRoute>().untukMencari
                val awal = remember { akun.profil.value?.lokasi?.let { Koordinat(it.latitude, it.longitude) } }
                // Patokan rumah lama tidak berlaku di alamat baru, jadi selalu ditanyakan lagi.
                var dipilih by remember { mutableStateOf<TitikTerpilih?>(null) }
                PilihTitikScreen("Pilih alamatmu", awal = awal, onKembali = kembali, onPilih = { dipilih = it })
                dipilih?.let { pilihan ->
                    IsianDialog(
                        judul = "Ada patokannya?",
                        penjelasan = "${pilihan.alamat.teks}. Patokan memudahkan orang menemukan tempatmu. Boleh dikosongkan.",
                        awal = "",
                        contoh = "Contoh: pagar hijau, sebelah masjid",
                        tombol = "Simpan alamat",
                        maks = 200,
                        onSimpan = { patokan ->
                            akun.ubahLokasi(LokasiDto(pilihan.titik.latitude, pilihan.titik.longitude, pilihan.alamat.teks, patokan), untukMencari)
                            dipilih = null
                            kembali()
                        },
                        onTutup = { dipilih = null },
                    )
                }
            }

            navigation<BagikanGraph>(startDestination = BagikanRoute) {
                composable<BagikanRoute> { e ->
                    BagikanScreen(
                        viewModel = e.bagikanViewModel(nav),
                        onKeluar = kembali,
                        onPilihTempat = { nav.navigate(BagikanTempatRoute) },
                        onTerkirim = { id -> nav.navigate(DonasiRoute(id)) { popUpTo<BagikanGraph> { inclusive = true } } },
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
            Column(Modifier.align(Alignment.BottomCenter).onSizeChanged { tinggiNavbar = with(kepadatan) { it.height.toDp() } }) {
                if (!adaInternet) PitaTanpaInternet()
                SempatBottomBar(tab.map { it.item }, tabAktif, onPilih = { keTab(tab[it].rute) })
            }
        }
    }

    if (pilihTempat) {
        PilihanTempatCari(
            lokasiHpMati = akun::lokasiHpMati,
            onPakaiHp = {
                pilihTempat = false
                akun.cariDariHp()
            },
            onPakaiAlamat = {
                pilihTempat = false
                nav.navigate(UbahAlamatRoute(untukMencari = true))
            },
            onTutup = { pilihTempat = false },
        )
    }
    sesiHabis?.let { sebab ->
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_keluar_akun,
            title = "Kamu perlu masuk lagi",
            message = sebab,
            primaryText = "Mengerti",
            onPrimary = { akun.keluar(onKeluar) },
            onDismiss = {},
            dismissible = false,
        )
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
