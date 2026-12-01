package com.sempatapps.navigation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.sempatapps.R
import com.sempatapps.core.designsystem.component.ItemNavbar
import com.sempatapps.core.designsystem.component.SempatBottomBar
import com.sempatapps.presentation.akun.AkunViewModel
import com.sempatapps.presentation.akun.formatNoHp
import com.sempatapps.presentation.bantuan.BantuanChatScreen
import com.sempatapps.presentation.bantuan.BantuanDetailScreen
import com.sempatapps.presentation.donation.TeleponPenerimaScreen
import com.sempatapps.presentation.bantuan.BantuanListScreen
import com.sempatapps.presentation.bantuan.BantuanViewModel
import com.sempatapps.presentation.penerima.AbuTeks
import com.sempatapps.presentation.penerima.AjukanBantuanScreen
import com.sempatapps.presentation.penerima.BerandaScreen
import com.sempatapps.presentation.penerima.ChatbotScreen
import com.sempatapps.presentation.penerima.DaftarPanganScreen
import com.sempatapps.presentation.penerima.DetailPanganScreen
import com.sempatapps.presentation.penerima.Latar
import com.sempatapps.presentation.penerima.Lokasi
import com.sempatapps.presentation.penerima.NotificationHelper
import com.sempatapps.presentation.penerima.NotifikasiScreen
import com.sempatapps.presentation.penerima.PilihAlamatScreen
import com.sempatapps.presentation.penerima.PilihLokasiScreen
import com.sempatapps.presentation.donation.ProfilDonaturScreen
import android.widget.Toast
import org.osmdroid.util.GeoPoint
import com.sempatapps.presentation.penerima.TealGelap
import com.sempatapps.presentation.penerima.TealMuda
import com.sempatapps.presentation.penerima.TombolTanyaYuk
import com.sempatapps.presentation.penerima.lokasiContoh
import com.sempatapps.presentation.penerima.panganContoh
import com.sempatapps.presentation.penerima.Pangan
import com.sempatapps.presentation.penerima.teksSisaWaktu
import com.sempatapps.domain.model.BantuanPenerima
import com.sempatapps.domain.model.StatusBantuan
import com.sempatapps.presentation.penerima.pesanAwalChat
import com.sempatapps.presentation.penerima.userContoh
import kotlinx.serialization.Serializable

// ---- Rute layar penerima (bagian 4: cari & minta bantuan, bagian 5: bantuan saya) ----
// Tiga tab di bottom bar (sesuai Figma: Beranda / Bantuan / Profil):
@Serializable internal object BerandaPenerimaRoute
@Serializable internal object BantuanPenerimaRoute
@Serializable internal object ProfilPenerimaRoute

// Layar di atas tab (bottom bar disembunyikan):
/** Semua pangan, dibuka dari "Lihat Semua" di beranda. */
@Serializable internal object PanganPenerimaRoute
/** Pangan contoh belum punya id, jadi dicari lewat namanya. Nanti diganti id donasi dari API. */
@Serializable internal data class DetailPanganRoute(val nama: String)
@Serializable internal object AjukanBantuanRoute
@Serializable internal object NotifikasiPenerimaRoute
@Serializable internal object PilihLokasiPenerimaRoute
@Serializable internal object PilihAlamatPenerimaRoute
@Serializable internal object ChatbotRoute
@Serializable internal data class DetailBantuanRoute(val id: String)
@Serializable internal data class ChatBantuanRoute(val id: String)
@Serializable internal data class TeleponDonaturRoute(val id: String)

/**
 * Semua layar penerima, dengan bottom bar Beranda / Bantuan / Profil.
 * Dipanggil dari [AppNavGraph] waktu yang masuk adalah penerima.
 *
 * @param onKeluar dipanggil setelah sesi dihapus (tombol Keluar di Profil).
 */
@Composable
fun PenerimaApp(
    onKeluar: () -> Unit,
    viewModel: AkunViewModel = hiltViewModel(),
    bantuanViewModel: BantuanViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val nama by viewModel.nama.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Dipakai bersama beberapa layar, jadi disimpan di sini (belum dari server).
    val daftarLokasi = remember { mutableStateListOf(*lokasiContoh.toTypedArray()) }
    var lokasiTerpilih by rememberSaveable { mutableIntStateOf(0) }
    val alamatTerpilih = daftarLokasi.getOrNull(lokasiTerpilih)?.alamat ?: userContoh.alamat
    val profil by viewModel.profil.collectAsStateWithLifecycle()
    val fotoProfil by viewModel.foto.collectAsStateWithLifecycle()
    val sedangProsesFoto by viewModel.sedangProses.collectAsStateWithLifecycle()
    val pesanAkun by viewModel.pesan.collectAsStateWithLifecycle()
    val konteks = LocalContext.current
    LaunchedEffect(pesanAkun) {
        pesanAkun?.let {
            Toast.makeText(konteks, it, Toast.LENGTH_LONG).show()
            viewModel.pesanDitampilkan()
        }
    }
    val titikAlamat = profil?.lokasi?.let { GeoPoint(it.latitude, it.longitude) }
    // Alamat waktu daftar jadi lokasi pertama (terpilih), di atas lokasi contoh.
    LaunchedEffect(profil) {
        val alamat = profil?.lokasi?.alamat?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (daftarLokasi.none { it.alamat == alamat }) {
            daftarLokasi.add(0, Lokasi(nama = "Alamat Utama", alamat = alamat))
            lokasiTerpilih = 0
        }
    }
    val pesanChat = remember { pesanAwalChat() }

    val izinNotifikasi = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { boleh ->
        if (boleh) tesNotifikasi(context)
    }

    val entry by navController.currentBackStackEntryAsState()
    val tujuan = entry?.destination
    val tabAktif = Tab.entries.firstOrNull { tujuan?.hasRoute(it.rute::class) == true }

    Scaffold(
        containerColor = Latar,
        bottomBar = {
            if (tabAktif != null) {
                SempatBottomBar(
                    items = Tab.entries.map { ItemNavbar(it.ikon, it.label) },
                    aktif = tabAktif.ordinal,
                    onPilih = { navController.bukaTab(Tab.entries[it].rute) },
                    latar = Latar,
                )
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = BerandaPenerimaRoute,
            modifier = Modifier.padding(padding),
        ) {
            composable<BerandaPenerimaRoute> {
                Box(Modifier.fillMaxSize()) {
                    BerandaScreen(
                        namaPengguna = nama.ifBlank { "Pengguna" },
                        lokasi = alamatTerpilih,
                        onNotifikasi = { navController.navigate(NotifikasiPenerimaRoute) },
                        onLokasi = { navController.navigate(PilihLokasiPenerimaRoute) },
                        onPanganClick = { navController.navigate(DetailPanganRoute(it.nama)) },
                        onMintaBantuan = { navController.navigate(AjukanBantuanRoute) },
                        onLihatSemua = { navController.navigate(PanganPenerimaRoute) },
                    )
                    TombolTanyaYuk(
                        onClick = { navController.navigate(ChatbotRoute) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                    )
                }
            }
            composable<PanganPenerimaRoute> {
                DaftarPanganScreen(
                    onMintaBantuan = { navController.navigate(AjukanBantuanRoute) },
                    onPanganClick = { navController.navigate(DetailPanganRoute(it.nama)) },
                    onKembali = { navController.popBackStack() },
                )
            }
            composable<BantuanPenerimaRoute> {
                Box(Modifier.fillMaxSize()) {
                    BantuanListScreen(
                        viewModel = bantuanViewModel,
                        onBantuanClick = { navController.navigate(DetailBantuanRoute(it.id)) },
                    )
                    TombolTanyaYuk(
                        onClick = { navController.navigate(ChatbotRoute) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                    )
                }
            }
            composable<ProfilPenerimaRoute> {
                // Tampilan profil sama dengan donatur (Figma), beda judul alamat dan avatar bawaan.
                ProfilDonaturScreen(
                    namaPengguna = nama.ifBlank { "Nama Pengguna" },
                    peranLabel = "Penerima Bantuan",
                    kotaLabel = profil?.kabupatenKota?.takeIf { it.isNotBlank() } ?: userContoh.kota,
                    nomorHp = profil?.noHp?.let(::formatNoHp) ?: "Nomor Handphone",
                    alamatUsaha = alamatTerpilih,
                    judulAlamat = "Alamat Saya",
                    avatarBawaan = R.drawable.avatar_penerima,
                    onBukaPilihAlamat = { navController.navigate(PilihLokasiPenerimaRoute) },
                    onKeluarAkun = { viewModel.keluar(onKeluar) },
                    fotoProfil = fotoProfil,
                    sedangProsesFoto = sedangProsesFoto,
                    onPilihFoto = viewModel::gantiFoto,
                    onHapusFoto = viewModel::hapusFoto,
                    titikAlamat = titikAlamat,
                )
            }

            composable<DetailPanganRoute> { e ->
                val nama = e.toRoute<DetailPanganRoute>().nama
                val pangan = panganContoh.firstOrNull { it.nama == nama }
                if (pangan == null) {
                    // Data contoh berubah dan nama tidak ditemukan lagi: kembali saja.
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    DetailPanganScreen(
                        pangan = pangan,
                        onKembali = { navController.popBackStack() },
                        onLihatStatus = { navController.lihatStatus() },
                        onAjukan = { bantuanViewModel.ajukan(pangan.keBantuan()) },
                    )
                }
            }
            composable<AjukanBantuanRoute> {
                AjukanBantuanScreen(
                    onKembali = { navController.popBackStack() },
                    onKeBeranda = { navController.bukaTab(BerandaPenerimaRoute) },
                    onLihatStatus = { navController.lihatStatus() },
                )
            }
            composable<NotifikasiPenerimaRoute> {
                NotifikasiScreen(
                    onKembali = { navController.popBackStack() },
                    onTesNotifikasi = {
                        val perluIzin = Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        if (perluIzin) izinNotifikasi.launch(Manifest.permission.POST_NOTIFICATIONS) else tesNotifikasi(context)
                    },
                )
            }
            composable<PilihLokasiPenerimaRoute> {
                PilihLokasiScreen(
                    daftar = daftarLokasi,
                    terpilih = lokasiTerpilih,
                    onPilih = {
                        lokasiTerpilih = it
                        // Lokasi terpilih = lokasi akun di server, dipakai untuk cari pangan terdekat.
                        daftarLokasi.getOrNull(it)?.let { l -> viewModel.ubahAlamat(l.alamat) }
                    },
                    onTambah = { navController.navigate(PilihAlamatPenerimaRoute) },
                    onKembali = { navController.popBackStack() },
                )
            }
            composable<PilihAlamatPenerimaRoute> {
                PilihAlamatScreen(
                    onKembali = { navController.popBackStack() },
                    onKonfirmasi = { alamat ->
                        daftarLokasi += Lokasi(nama = "Alamat ${daftarLokasi.size + 1}", alamat = alamat)
                        lokasiTerpilih = daftarLokasi.lastIndex
                        viewModel.ubahAlamat(alamat)
                        navController.popBackStack()
                    },
                )
            }
            composable<ChatbotRoute> {
                ChatbotScreen(onKembali = { navController.popBackStack() }, pesan = pesanChat)
            }
            composable<DetailBantuanRoute> { e ->
                BantuanDetailScreen(
                    bantuanId = e.toRoute<DetailBantuanRoute>().id,
                    viewModel = bantuanViewModel,
                    onBackClick = { navController.popBackStack() },
                    onChatClick = { navController.navigate(ChatBantuanRoute(it.id)) },
                    onCallClick = { navController.navigate(TeleponDonaturRoute(it.id)) },
                )
            }
            composable<ChatBantuanRoute> { e ->
                val id = e.toRoute<ChatBantuanRoute>().id
                BantuanChatScreen(
                    bantuanId = id,
                    viewModel = bantuanViewModel,
                    onBackClick = { navController.popBackStack() },
                    onTelpClick = { navController.navigate(TeleponDonaturRoute(id)) },
                )
            }
            composable<TeleponDonaturRoute> { e ->
                val id = e.toRoute<TeleponDonaturRoute>().id
                val bantuan by bantuanViewModel.uiState.collectAsStateWithLifecycle()
                TeleponPenerimaScreen(
                    namaPenerima = bantuan.semuaBantuan.firstOrNull { it.id == id }?.namaDonatur ?: "Donatur",
                    labelPeran = "Pemberi Bantuan",
                    onEndCallClick = { navController.popBackStack() },
                )
            }
        }
    }
}

private enum class Tab(val ikon: Int, val label: String, val rute: Any) {
    BERANDA(R.drawable.ic_home, "Beranda", BerandaPenerimaRoute),
    BANTUAN(R.drawable.ic_order, "Bantuan", BantuanPenerimaRoute),
    PROFIL(R.drawable.ic_profile, "Profil", ProfilPenerimaRoute),
}

/** Pangan yang diajukan → kartu di tab Bantuan (data contoh sampai tersambung ke server). */
private fun Pangan.keBantuan() = BantuanPenerima(
    id = "ajuan_$nama",
    namaPangan = nama,
    kategori = kategori,
    jumlah = "$beratGram g",
    namaDonatur = donatur,
    alamatPengambilan = alamatPengambilan,
    jarak = "${jarakKm.toString().replace('.', ',')} km",
    batasPengambilan = teksSisaWaktu(sisaMenit),
    tanggalPengajuan = "Hari ini",
    catatanDonatur = "Menunggu persetujuan donatur.",
    imageName = when (kategori) {
        "Kebutuhan Pokok" -> "kategori_kebutuhan_pokok"
        "Sayur & Buah" -> "kategori_sayur_buah"
        "Makanan Siap Saji" -> "kategori_makanan_siap_saji"
        "Roti & Kue" -> "kategori_roti_kue"
        else -> "kategori_lainnya"
    },
    status = StatusBantuan.DISIAPKAN,
)

/** Status pengajuan dilihat di tab Bantuan. */
private fun NavHostController.lihatStatus() = bukaTab(BantuanPenerimaRoute)

private fun tesNotifikasi(context: Context) {
    NotificationHelper.createChannel(context)
    NotificationHelper.show(context, "Pangan siap diambil", "Ini contoh notifikasi dari SEMPAT.")
}
