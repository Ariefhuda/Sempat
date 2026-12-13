package com.sempatapps.presentation.umum

import com.sempatapps.presentation.donatur.lewatBatas
import com.sempatapps.presentation.donatur.DialogSetujui
import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.designsystem.component.PesanDialog
import com.sempatapps.core.designsystem.component.kerangkaTahapan
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.sempatapps.core.designsystem.component.DaftarTahap
import com.sempatapps.core.designsystem.component.FotoOrang
import com.sempatapps.core.designsystem.component.FotoPangan
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.KeadaanTahap
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.NadaLabel
import com.sempatapps.core.designsystem.component.PenandaPeta
import com.sempatapps.core.designsystem.component.Peta3D
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.core.designsystem.component.Tahap
import com.sempatapps.core.designsystem.component.TombolBahaya
import com.sempatapps.core.designsystem.component.kalauSiap
import com.sempatapps.core.util.petunjukJalan
import com.sempatapps.core.util.telepon
import com.sempatapps.data.location.Koordinat
import com.sempatapps.data.remote.DonasiDto
import com.sempatapps.data.remote.PengajuanDto
import com.sempatapps.data.repository.Muat
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.isiAtauNull
import com.sempatapps.data.repository.muat
import com.sempatapps.data.repository.pesanPengguna
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.domain.model.formatNoHp
import com.sempatapps.domain.model.sisaWaktuMendesak
import com.sempatapps.domain.model.tulisJarak
import com.sempatapps.domain.model.tulisWaktu
import com.sempatapps.navigation.PengambilanRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PengambilanViewModel @Inject constructor(
    simpanan: SavedStateHandle,
    private val repository: SempatRepository,
) : ViewModel() {
    private val id = simpanan.toRoute<PengambilanRoute>().id

    private val _isi = MutableStateFlow<Muat<PengajuanDto>>(Muat.Memuat)
    val isi = _isi.asStateFlow()

    private val _sibuk = MutableStateFlow(false)
    val sibuk = _sibuk.asStateFlow()

    private val _galat = MutableStateFlow<String?>(null)
    val galat = _galat.asStateFlow()

    /** Keadaannya bisa berubah dari HP orang lain (disetujui, sudah diambil), jadi disegarkan berkala. */
    suspend fun segarkanTerus() {
        while (true) {
            _isi.muat { repository.pakai { permintaan(it, id) } }
            delay(10_000)
        }
    }

    fun muatUlang() {
        viewModelScope.launch { _isi.muat { repository.pakai { permintaan(it, id) } } }
    }

    fun jawab(aksi: String, selesai: () -> Unit = {}) {
        if (_sibuk.value) return
        _sibuk.value = true
        viewModelScope.launch {
            try {
                _isi.value = Muat.Siap(repository.pakai { jawabPermintaan(it, id, aksi) })
                selesai()
                // Balasan aksi belum tentu membawa data lengkap (foto, alamat), jadi ambil lagi.
                _isi.muat { repository.pakai { permintaan(it, id) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _galat.value = e.pesanPengguna()
            } finally {
                _sibuk.value = false
            }
        }
    }

    fun galatDitampilkan() {
        _galat.value = null
    }
}

private enum class Konfirmasi { TERIMA, BATAL, TOLAK, SETUJU, DISERAHKAN, TIDAK_DATANG }

/** Satu permintaan dari awal sampai pangan diterima, dilihat dari sisi donatur atau penerima. */
@Composable
fun PengambilanScreen(
    peran: HomeRole,
    onKembali: () -> Unit,
    onChat: (String) -> Unit,
    onLapor: (String) -> Unit,
    viewModel: PengambilanViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val isi by viewModel.isi.collectAsStateWithLifecycle()
    val sibuk by viewModel.sibuk.collectAsStateWithLifecycle()
    val galat by viewModel.galat.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var tanya by rememberSaveable { mutableStateOf<Konfirmasi?>(null) }
    var terimaKasih by rememberSaveable { mutableStateOf(false) }
    val p = isi.isiAtauNull
    val donatur = peran == HomeRole.DONOR

    LaunchedEffect(Unit) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.segarkanTerus() } }

    LayarSempat(
        judul = if (donatur) "Permintaan" else "Pengambilan",
        onKembali = onKembali,
        bawah = when {
            p == null -> null
            donatur && p.status == "MENUNGGU" -> ({
                PrimaryButton(if (sibuk) "Menyimpan…" else "Setujui permintaan", { tanya = Konfirmasi.SETUJU }, enabled = !sibuk)
                TombolBahaya("Tolak", { tanya = Konfirmasi.TOLAK }, enabled = !sibuk)
            })
            // Banyak penerima lupa menekan tombolnya, jadi donatur juga bisa menutupnya.
            donatur && p.status == "DISETUJUI" -> ({
                PrimaryButton(if (sibuk) "Menyimpan…" else "Sudah diambil", { tanya = Konfirmasi.DISERAHKAN }, enabled = !sibuk)
                TombolBahaya("Orangnya tidak datang", { tanya = Konfirmasi.TIDAK_DATANG }, enabled = !sibuk)
            })
            !donatur && p.status == "DISETUJUI" -> ({
                PrimaryButton(if (sibuk) "Menyimpan…" else "Sudah kuambil", { tanya = Konfirmasi.TERIMA }, enabled = !sibuk)
            })
            else -> null
        },
    ) {
        kalauSiap(isi, viewModel::muatUlang, kerangka = { kerangkaTahapan() }) { permintaan ->
            val d = permintaan.donasi
            item { KartuKeadaan(permintaan, donatur) }

            if (permintaan.status == "DISETUJUI" || permintaan.status == "MENUNGGU") {
                item {
                    Kartu {
                        Text("Tahapan", style = Title)
                        DaftarTahap(tahapan(permintaan, donatur))
                    }
                }
            }

            if (d != null && !donatur && permintaan.status == "DISETUJUI") item { TempatAmbil(d) }

            item {
                Kartu {
                    val nama = if (donatur) permintaan.namaPenerima else d?.namaDonatur.orEmpty()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FotoOrang(if (donatur) permintaan.fotoPenerima else d?.fotoDonatur, nama, ukuran = 60.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(nama, style = Title)
                            val rincian = listOfNotNull(
                                permintaan.jarakKm?.let { "${tulisJarak(it)} dari tempat ambil" }.takeIf { donatur },
                                permintaan.wilayahPenerima.ifBlank { null }.takeIf { donatur },
                                "Donatur".takeIf { !donatur },
                            )
                            Text(rincian.joinToString(", "), style = Caption)
                        }
                    }
                    if (donatur) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (permintaan.ktpTerisi) LabelStatus("Data KTP terisi")
                            permintaan.jumlahOrang?.let { LabelStatus("Untuk $it orang", NadaLabel.HANGAT) }
                        }
                    }
                    if (permintaan.catatan.isNotBlank()) Text(if (peran == HomeRole.DONOR) "“${permintaan.catatan}”" else "Pesanmu: “${permintaan.catatan}”", style = Body)
                    val noHp = permintaan.noHpKontak
                    if (noHp != null) {
                        Text(formatNoHp(noHp), style = Body)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SecondaryButton("Chat", { onChat(permintaan.id) }, Modifier.weight(1f), ikon = Icons.AutoMirrored.Outlined.Chat)
                            SecondaryButton("Telepon", { telepon(context, noHp) }, Modifier.weight(1f), ikon = Icons.Outlined.Call)
                        }
                    } else if (permintaan.status == "MENUNGGU") {
                        Text("Nomor HP dan chat terbuka setelah permintaan disetujui.", style = Caption)
                    }
                }
            }

            if (d != null) {
                item {
                    Kartu {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FotoPangan(d.fotoUrl, d.kategori, Modifier.size(84.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(d.nama, style = Title)
                                Text(d.jumlah, style = Body)
                                Text("Ambil sebelum ${tulisWaktu(d.batasAmbil)}", style = Caption)
                            }
                        }
                        if (d.catatan.isNotBlank()) Text(d.catatan, style = Body)
                    }
                }
            }

            if (!donatur && (permintaan.status == "MENUNGGU" || permintaan.status == "DISETUJUI")) {
                item { TombolBahaya("Batalkan permintaan", { tanya = Konfirmasi.BATAL }, enabled = !sibuk) }
            }
            if (permintaan.status != "MENUNGGU") {
                item { TautanTeks("Ada masalah? Laporkan orang ini", { onLapor(permintaan.id) }) }
            }
        }
    }

    galat?.let { PesanDialog(it, viewModel::galatDitampilkan) }

    when (tanya) {
        Konfirmasi.SETUJU -> p?.let {
            DialogSetujui(it, permintaanLain = 0, onTutup = { tanya = null }) {
                tanya = null
                viewModel.jawab("setujui")
            }
        }
        Konfirmasi.DISERAHKAN -> SempatDialog(
            illustrationRes = R.drawable.popup_distributed_success,
            title = "Pangannya sudah diambil?",
            message = "Tekan ini setelah pangannya benar-benar diserahkan ke ${p?.namaPenerima.orEmpty()}.",
            secondaryText = "Belum",
            primaryText = "Ya, sudah",
            onPrimary = {
                tanya = null
                viewModel.jawab("diserahkan")
            },
            onDismiss = { tanya = null },
        )
        Konfirmasi.TIDAK_DATANG -> SempatDialog(
            illustrationRes = R.drawable.ilustrasi_batalkan,
            title = "Orangnya tidak datang?",
            message = "Coba telepon dulu, siapa tahu masih di jalan. Kalau dilanjutkan, pangannya bisa diminta orang lain selama waktunya masih ada.",
            secondaryText = "Tunggu dulu",
            primaryText = "Tidak datang",
            onPrimary = {
                tanya = null
                viewModel.jawab("tidak-datang")
            },
            onDismiss = { tanya = null },
        )
        Konfirmasi.TERIMA -> SempatDialog(
            illustrationRes = R.drawable.popup_distributed_success,
            title = "Pangannya sudah di tanganmu?",
            message = "Tekan ini hanya setelah pangannya benar-benar kamu terima.",
            secondaryText = "Belum",
            primaryText = "Ya, sudah",
            onPrimary = {
                tanya = null
                viewModel.jawab("diterima") { terimaKasih = true }
            },
            onDismiss = { tanya = null },
        )
        Konfirmasi.BATAL -> SempatDialog(
            illustrationRes = R.drawable.ilustrasi_batalkan,
            title = "Batalkan permintaan?",
            message = "Pangannya akan ditawarkan lagi ke penerima lain.",
            secondaryText = "Tidak jadi",
            primaryText = "Ya, batalkan",
            onPrimary = {
                tanya = null
                viewModel.jawab("batal")
            },
            onDismiss = { tanya = null },
        )
        Konfirmasi.TOLAK -> SempatDialog(
            illustrationRes = R.drawable.ilustrasi_batalkan,
            title = "Tolak permintaan ini?",
            message = "${p?.namaPenerima.orEmpty()} akan diberi tahu dan bisa mencari pangan lain.",
            secondaryText = "Tidak jadi",
            primaryText = "Ya, tolak",
            onPrimary = {
                tanya = null
                viewModel.jawab("tolak", onKembali)
            },
            onDismiss = { tanya = null },
        )
        null -> Unit
    }
    if (terimaKasih) {
        SempatDialog(
            illustrationRes = R.drawable.popup_donation_success,
            title = "Selamat menikmati!",
            message = "Donaturnya sudah diberi tahu bahwa pangannya sampai.",
            primaryText = "Selesai",
            onPrimary = {
                terimaKasih = false
                onKembali()
            },
            onDismiss = { terimaKasih = false },
        )
    }
}

@Composable
private fun KartuKeadaan(p: PengajuanDto, donatur: Boolean) {
    val batas = p.donasi?.batasAmbil
    val (label, nada, judul, isi) = when (p.status) {
        "MENUNGGU" -> if (donatur) {
            Keadaan("Menunggu jawabanmu", NadaLabel.HANGAT, "${p.namaPenerima} meminta panganmu", "Setujui kalau cocok. Alamat dan nomormu baru terlihat setelah itu.")
        } else {
            Keadaan("Menunggu donatur", NadaLabel.HANGAT, "Permintaanmu sudah terkirim", "Kami kabari begitu donatur menjawab.")
        }
        "DISETUJUI" -> if (donatur) {
            if (p.donasi?.lewatBatas() == true) {
                Keadaan("Waktunya lewat", NadaLabel.HANGAT, "Pangannya sudah diambil?", "Tandai di bawah, supaya donasi ini selesai.")
            } else {
                Keadaan("Disetujui", NadaLabel.BIRU, "${p.namaPenerima} akan datang", "Siapkan pangannya. Paling lambat diambil ${batas?.let(::tulisWaktu) ?: "-"}.")
            }
        } else {
            Keadaan(batas?.let { sisaWaktuMendesak(it) } ?: "Siap diambil", NadaLabel.BIRU, "Ambil sebelum ${batas?.let(::tulisWaktu) ?: "-"}", "Kabari donatur lewat chat sebelum berangkat.")
        }
        "DITERIMA" -> Keadaan("Selesai", NadaLabel.HIJAU, "Pangan sudah diterima", if (donatur) "Terima kasih sudah berbagi." else "Semoga bermanfaat.")
        "HABIS" -> Keadaan("Waktu habis", NadaLabel.ABU, "Waktu ambilnya sudah habis", if (donatur) "Permintaan ini belum sempat dijawab." else "Donatur belum sempat menjawab. Coba pangan lain di dekatmu.")
        "TIDAK_DATANG" -> Keadaan("Tidak diambil", NadaLabel.ABU, "Pangan tidak jadi diambil", if (donatur) "Kalau waktunya masih ada, pangannya sudah ditawarkan lagi." else "Kalau tidak bisa datang, batalkan lebih awal supaya orang lain bisa mengambilnya.")
        "DITOLAK" -> Keadaan("Tidak disetujui", NadaLabel.ABU, "Permintaan ini tidak disetujui", if (donatur) "Kamu bisa menyetujui permintaan lain." else "Jangan berkecil hati, masih ada pangan lain di sekitarmu.")
        else -> Keadaan("Dibatalkan", NadaLabel.ABU, "Permintaan dibatalkan", "Tidak ada yang perlu dilakukan lagi.")
    }
    Kartu(warna = nada.latar, garis = null) {
        // Labelnya putih supaya terbaca di atas kartu berwarna.
        LabelStatus(label, nada, Modifier.clip(CircleShape).background(Color.White))
        Text(judul, style = Heading3)
        Text(isi, style = Body)
    }
}

private data class Keadaan(val label: String, val nada: NadaLabel, val judul: String, val isi: String)

@Composable
private fun TempatAmbil(d: DonasiDto) {
    val context = LocalContext.current
    val titik = Koordinat(d.latitude, d.longitude)
    Kartu {
        Text("Tempat ambil", style = Title)
        Peta3D(
            pusat = titik,
            zoomAwal = 16.8,
            penanda = listOf(PenandaPeta(d.donaturId, d.namaDonatur, titik, d.fotoDonatur)),
            bisaDigeser = false,
            modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)),
        )
        BarisInfo(Icons.Outlined.Place, d.alamatAmbil, keterangan = d.patokan.ifBlank { null }?.let { "Patokan: $it" })
        SecondaryButton("Petunjuk jalan", { petunjukJalan(context, titik, d.namaDonatur) }, ikon = Icons.Outlined.Directions)
    }
}

/** Tahap yang sudah lewat, sedang berjalan, dan berikutnya. */
internal fun tahapan(p: PengajuanDto, donatur: Boolean): List<Tahap> {
    val disetujui = p.status == "DISETUJUI"
    val selesai = p.status == "DITERIMA"
    val batas = p.donasi?.batasAmbil?.let { "Paling lambat ${tulisWaktu(it)}" }
    fun keadaan(lewat: Boolean, sekarang: Boolean) = when {
        lewat -> KeadaanTahap.SELESAI
        sekarang -> KeadaanTahap.SEKARANG
        else -> KeadaanTahap.NANTI
    }
    return if (donatur) {
        listOf(
            Tahap("Permintaan masuk", null, KeadaanTahap.SELESAI),
            Tahap("Kamu menyetujui", "Kamu di tahap ini".takeIf { p.status == "MENUNGGU" }, keadaan(disetujui || selesai, p.status == "MENUNGGU")),
            Tahap("Siapkan pangan, penerima datang", batas, keadaan(selesai, disetujui)),
            Tahap("Tandai “Sudah diambil”", "Bisa kamu atau penerima yang menekannya", keadaan(selesai, false)),
        )
    } else {
        listOf(
            Tahap("Permintaan terkirim", null, KeadaanTahap.SELESAI),
            Tahap("Donatur menyetujui", "Sedang menunggu".takeIf { p.status == "MENUNGGU" }, keadaan(disetujui || selesai, p.status == "MENUNGGU")),
            Tahap("Ambil pangannya", batas, keadaan(selesai, disetujui)),
            Tahap("Tekan “Sudah kuambil”", null, keadaan(selesai, false)),
        )
    }
}
