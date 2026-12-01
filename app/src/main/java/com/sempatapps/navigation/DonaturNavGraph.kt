package com.sempatapps.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import org.osmdroid.util.GeoPoint
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.sempatapps.R
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.component.ItemNavbar
import com.sempatapps.core.designsystem.component.SempatBottomBar
import com.sempatapps.domain.model.Donation
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.presentation.akun.AkunViewModel
import com.sempatapps.presentation.akun.formatNoHp
import com.sempatapps.presentation.donation.DetailDonasiDonaturScreen
import com.sempatapps.presentation.donation.DonasiDonaturItem
import com.sempatapps.presentation.donation.DonationFlowScreen
import com.sempatapps.presentation.donation.KategoriPangan
import com.sempatapps.presentation.donation.PanganSayaScreen
import com.sempatapps.presentation.donation.PanganTab
import com.sempatapps.presentation.donation.PesanDonaturScreen
import com.sempatapps.presentation.donation.PilihAlamatDonaturScreen
import com.sempatapps.presentation.donation.ProfilDonaturScreen
import com.sempatapps.presentation.donation.TahapBantuan
import com.sempatapps.presentation.donation.TeleponPenerimaScreen
import com.sempatapps.presentation.donation.sampleDonasiDonaturList
import com.sempatapps.presentation.home.DonationDialog
import com.sempatapps.presentation.home.DonorHome
import com.sempatapps.presentation.home.HomeViewModel
import com.sempatapps.presentation.home.NoticesPage
import com.sempatapps.presentation.home.photoRes
import kotlinx.serialization.Serializable

// ---- Rute layar donatur (bagian 2: donasi, bagian 3: kelola donasi) ----
// Tiga tab di bottom bar:
@Serializable internal object BerandaDonaturRoute
@Serializable internal object PanganSayaRoute
@Serializable internal object ProfilDonaturRoute

// Layar di atas tab (bottom bar disembunyikan):
@Serializable internal object NotifikasiDonaturRoute
@Serializable internal object DonasiBaruRoute
@Serializable internal data class DetailDonasiRoute(val id: String)
@Serializable internal data class ChatPenerimaRoute(val id: String)
@Serializable internal data class TeleponPenerimaRoute(val id: String)
@Serializable internal object PilihAlamatDonaturRoute

private enum class TabDonatur(val item: ItemNavbar, val rute: Any) {
    BERANDA(ItemNavbar(R.drawable.ic_home, "Beranda"), BerandaDonaturRoute),
    PANGAN(ItemNavbar(R.drawable.ic_food, "Pangan"), PanganSayaRoute),
    PROFIL(ItemNavbar(R.drawable.ic_profile, "Profil"), ProfilDonaturRoute),
}

/**
 * Semua layar donatur, dengan bottom bar Beranda / Pangan / Profil.
 * Dipanggil dari [AppNavGraph] waktu yang masuk adalah donatur.
 *
 * @param onKeluar dipanggil setelah sesi dihapus (tombol Keluar di Profil).
 */
@Composable
fun DonaturApp(
    onKeluar: () -> Unit,
    homeViewModel: HomeViewModel = hiltViewModel(),
    akunViewModel: AkunViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val repository = homeViewModel.repository
    val data by repository.observe(HomeRole.DONOR).collectAsStateWithLifecycle()
    val nama by akunViewModel.nama.collectAsStateWithLifecycle()
    val profil by akunViewModel.profil.collectAsStateWithLifecycle()
    val fotoProfil by akunViewModel.foto.collectAsStateWithLifecycle()
    val sedangProsesFoto by akunViewModel.sedangProses.collectAsStateWithLifecycle()
    val pesanAkun by akunViewModel.pesan.collectAsStateWithLifecycle()
    val konteks = LocalContext.current
    LaunchedEffect(pesanAkun) {
        pesanAkun?.let {
            Toast.makeText(konteks, it, Toast.LENGTH_LONG).show()
            akunViewModel.pesanDitampilkan()
        }
    }
    val titikAlamat = profil?.lokasi?.let { GeoPoint(it.latitude, it.longitude) }
    LaunchedEffect(Unit) { homeViewModel.refresh(HomeRole.DONOR) }

    // Donasi milik donatur di layar Pangan Saya. Belum dari server: data contoh
    // ditambah donasi yang baru dibuat lewat alur Donasi.
    val daftarDonasi = remember { mutableStateListOf(*sampleDonasiDonaturList.toTypedArray()) }
    var alamatUsaha by rememberSaveable { mutableStateOf("Jalan Jamin Ginting Medan, Sumatera Utara") }
    // Alamat usaha awal = alamat yang dipilih waktu daftar.
    LaunchedEffect(profil) { profil?.lokasi?.alamat?.takeIf { it.isNotBlank() }?.let { alamatUsaha = it } }
    var donasiDibuka by remember { mutableStateOf<Donation?>(null) }

    fun ubahDonasi(id: String, ubah: (DonasiDonaturItem) -> DonasiDonaturItem) {
        val i = daftarDonasi.indexOfFirst { it.id == id }
        if (i != -1) daftarDonasi[i] = ubah(daftarDonasi[i])
    }

    val entry by navController.currentBackStackEntryAsState()
    val tujuan = entry?.destination
    val tabAktif = TabDonatur.entries.firstOrNull { tab ->
        tujuan?.hasRoute(tab.rute::class) == true
    }

    Scaffold(
        containerColor = Canvas,
        bottomBar = {
            if (tabAktif != null) {
                SempatBottomBar(
                    items = TabDonatur.entries.map { it.item },
                    aktif = tabAktif.ordinal,
                    onPilih = { navController.bukaTab(TabDonatur.entries[it].rute) },
                )
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = BerandaDonaturRoute,
            modifier = Modifier.padding(padding),
        ) {
            composable<BerandaDonaturRoute> {
                DonorHome(
                    data = data,
                    onNotices = { navController.navigate(NotifikasiDonaturRoute) },
                    onFood = { navController.bukaTab(PanganSayaRoute) },
                    onDonation = { donasiDibuka = it },
                    onCreateDonation = { navController.navigate(DonasiBaruRoute) },
                )
            }
            composable<PanganSayaRoute> {
                PanganSayaScreen(
                    items = daftarDonasi,
                    onItemClick = { navController.navigate(DetailDonasiRoute(it.id)) },
                )
            }
            composable<ProfilDonaturRoute> {
                ProfilDonaturScreen(
                    namaPengguna = nama.ifBlank { "Nama Pengguna" },
                    kotaLabel = profil?.kabupatenKota?.takeIf { it.isNotBlank() } ?: "Medan, Sumatera Utara",
                    nomorHp = profil?.noHp?.let(::formatNoHp) ?: "Nomor Handphone",
                    alamatUsaha = alamatUsaha,
                    onBukaPilihAlamat = { navController.navigate(PilihAlamatDonaturRoute) },
                    onKeluarAkun = { akunViewModel.keluar(onKeluar) },
                    fotoProfil = fotoProfil,
                    sedangProsesFoto = sedangProsesFoto,
                    onPilihFoto = akunViewModel::gantiFoto,
                    onHapusFoto = akunViewModel::hapusFoto,
                    titikAlamat = titikAlamat,
                )
            }

            composable<NotifikasiDonaturRoute> {
                NoticesPage(data, onBack = { navController.popBackStack() }) {
                    repository.markNoticeRead(HomeRole.DONOR, it)
                }
            }
            composable<DonasiBaruRoute> {
                DonationFlowScreen(
                    defaultPickupAddress = data.pickupAddress.ifBlank { alamatUsaha },
                    onCloseToHome = { navController.bukaTab(BerandaDonaturRoute) },
                    onDonationCreated = { donasi, penerima ->
                        repository.addDonation(donasi, penerima)
                        daftarDonasi.removeAll { it.id == donasi.id }
                        daftarDonasi.add(0, donasi.keItemPanganSaya(penerima))
                    },
                    onRecipientAssigned = { donasi, penerima ->
                        repository.markDonationAssigned(donasi, penerima)
                        ubahDonasi(donasi.id) {
                            it.copy(tab = PanganTab.PROSES, tahap = TahapBantuan.DISIAPKAN, namaPenerima = penerima)
                        }
                    },
                    onViewDonationDetail = { donasi ->
                        navController.navigate(DetailDonasiRoute(donasi.id)) {
                            popUpTo(PanganSayaRoute)
                        }
                    },
                )
            }
            composable<DetailDonasiRoute> { e ->
                val id = e.toRoute<DetailDonasiRoute>().id
                val item = daftarDonasi.firstOrNull { it.id == id }
                if (item == null) {
                    // Donasi sudah dibatalkan/dihapus: kembali ke daftar.
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    DetailDonasiDonaturScreen(
                        item = item,
                        onBackClick = { navController.popBackStack() },
                        onLihatPenerimaClick = {
                            // Belum ada daftar pengajuan dari server: anggap penerima contoh disetujui.
                            ubahDonasi(id) {
                                it.copy(
                                    tab = PanganTab.PROSES,
                                    tahap = TahapBantuan.DISIAPKAN,
                                    namaPenerima = it.namaPenerima ?: "Panti Asuhan\nFasilkom",
                                )
                            }
                        },
                        onPesanClick = { navController.navigate(ChatPenerimaRoute(id)) },
                        onTelpClick = { navController.navigate(TeleponPenerimaRoute(id)) },
                        onStatusUpdated = { tahap ->
                            ubahDonasi(id) {
                                it.copy(tahap = tahap, tab = if (tahap == TahapBantuan.SELESAI) PanganTab.SELESAI else it.tab)
                            }
                        },
                        onDonasiCancelled = {
                            daftarDonasi.removeAll { it.id == id }
                            navController.popBackStack()
                        },
                    )
                }
            }
            composable<ChatPenerimaRoute> { e ->
                val id = e.toRoute<ChatPenerimaRoute>().id
                val item = daftarDonasi.firstOrNull { it.id == id }
                if (item == null) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    PesanDonaturScreen(
                        item = item,
                        onBackClick = { navController.popBackStack() },
                        onTelpClick = { navController.navigate(TeleponPenerimaRoute(id)) },
                        onRincianClick = { navController.popBackStack(DetailDonasiRoute(id), inclusive = false) },
                    )
                }
            }
            composable<TeleponPenerimaRoute> { e ->
                val id = e.toRoute<TeleponPenerimaRoute>().id
                val item = daftarDonasi.firstOrNull { it.id == id }
                TeleponPenerimaScreen(
                    namaPenerima = item?.namaPenerima ?: "Penerima",
                    onEndCallClick = { navController.popBackStack() },
                )
            }
            composable<PilihAlamatDonaturRoute> {
                PilihAlamatDonaturScreen(
                    initialQuery = alamatUsaha,
                    onBackClick = { navController.popBackStack() },
                    onKonfirmasiAlamat = { alamat ->
                        alamatUsaha = alamat
                        akunViewModel.ubahAlamat(alamat)
                        navController.popBackStack()
                    },
                )
            }
        }
    }

    donasiDibuka?.let { DonationDialog(it, onDismiss = { donasiDibuka = null }) }
}

/** Donasi baru dari alur Donasi → kartu di Pangan Saya. */
private fun Donation.keItemPanganSaya(penerima: String?) = DonasiDonaturItem(
    id = id,
    nama = name,
    kategoriLabel = category,
    kategoriFilter = when (category) {
        "Kebutuhan Pokok" -> KategoriPangan.KEBUTUHAN_POKOK
        "Sayur & Buah" -> KategoriPangan.SAYUR_BUAH
        "Makanan Siap Saji", "Roti & Kue" -> KategoriPangan.MAKANAN_SIAP_SAJI
        else -> null
    },
    berat = quantity,
    tab = if (penerima == null) PanganTab.AKTIF else PanganTab.PROSES,
    tahap = if (penerima == null) TahapBantuan.MENUNGGU_KONFIRMASI else TahapBantuan.DISIAPKAN,
    namaPenerima = penerima,
    imageRes = photoRes(imageName),
)
