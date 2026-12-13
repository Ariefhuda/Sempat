package com.sempatapps.presentation.donatur

import kotlinx.coroutines.flow.drop
import com.sempatapps.presentation.umum.rememberNotifikasiNyala
import com.sempatapps.presentation.umum.KartuNotifikasiMati
import com.sempatapps.presentation.umum.KartuCaraPakai
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.core.designsystem.component.kerangkaBerandaDonatur
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.LatarLembut
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.FotoOrang
import com.sempatapps.core.designsystem.component.JudulBagian
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.KartuPangan
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.NadaLabel
import com.sempatapps.core.designsystem.component.PesanKosong
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.kalauSiap
import com.sempatapps.data.location.LokasiPengguna
import com.sempatapps.data.location.PencariTitik
import com.sempatapps.data.remote.DonasiDto
import com.sempatapps.data.remote.OrangSekitarDto
import com.sempatapps.data.remote.RingkasanDonaturDto
import com.sempatapps.data.repository.Muat
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.muat
import com.sempatapps.domain.model.tulisBerat
import com.sempatapps.domain.model.tulisJarak
import com.sempatapps.domain.model.tulisWaktu
import com.sempatapps.presentation.umum.KepalaBeranda
import com.sempatapps.presentation.umum.LayarBeranda
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class IsiBerandaDonatur(
    val donasi: List<DonasiDto>,
    val sekitar: List<OrangSekitarDto>,
    val ringkasan: RingkasanDonaturDto,
    val notifikasiBaru: Int,
    val chatBaru: Int,
)

@HiltViewModel
class BerandaDonaturViewModel @Inject constructor(
    private val repository: SempatRepository,
    private val lokasi: LokasiPengguna,
    private val pencari: PencariTitik,
) : ViewModel() {
    val radiusKm = lokasi.radiusKm.stateIn(viewModelScope, SharingStarted.Eagerly, 3)
    val titik = pencari.terakhir

    private val _isi = MutableStateFlow<Muat<IsiBerandaDonatur>>(Muat.Memuat)
    val isi = _isi.asStateFlow()

    init {
        viewModelScope.launch { pencari.diganti.drop(1).collect { muatUlang() } }
    }

    suspend fun muatUlang() {
        val titik = runCatching { pencari.perbarui() }.getOrNull()?.titik
        val km = lokasi.radiusKm.first()
        _isi.muat {
            repository.pakai { t ->
                IsiBerandaDonatur(
                    donasi = donasiSaya(t),
                    sekitar = orangSekitar(t, titik?.latitude, titik?.longitude, km),
                    ringkasan = ringkasanDonatur(t),
                    notifikasiBaru = notifikasiSaya(t).count { !it.dibaca },
                    chatBaru = daftarChat(t).sumOf { it.belumDibaca },
                )
            }
        }
    }

    fun cobaLagi() {
        viewModelScope.launch { muatUlang() }
    }
}

@Composable
fun BerandaDonaturScreen(
    nama: String,
    onBagikan: () -> Unit,
    onSekitar: () -> Unit,
    onPangan: () -> Unit,
    onDonasi: (String) -> Unit,
    onNotifikasi: () -> Unit,
    onChat: () -> Unit,
    onPertanyaan: () -> Unit,
    onUbahAlamat: () -> Unit,
    viewModel: BerandaDonaturViewModel = hiltViewModel(),
) {
    val isi by viewModel.isi.collectAsStateWithLifecycle()
    val radius by viewModel.radiusKm.collectAsStateWithLifecycle()
    val titik by viewModel.titik.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.muatUlang() } }

    val notifikasiNyala = rememberNotifikasiNyala()

    LayarBeranda(
        gelap = true,
        kepala = {
            KepalaBeranda(
                gelap = true,
                nama = nama,
                judul = "Ada pangan berlebih?",
                gambar = R.drawable.seller_hero,
                titik = titik,
                keterangan = "Penerima dalam $radius km",
                notifikasiBaru = (isi as? Muat.Siap)?.isi?.notifikasiBaru ?: 0,
                onNotifikasi = onNotifikasi,
                chatBaru = (isi as? Muat.Siap)?.isi?.chatBaru ?: 0,
                onChat = onChat,
                onUbahAlamat = onUbahAlamat,
            )
        },
    ) {
        item(key = "bagikan") {
            Kartu {
                Text("Bagikan pangan", style = Heading3)
                Text("Isi singkat, lalu penerima di sekitarmu bisa meminta.", style = Body)
                PrimaryButton("Mulai berbagi", onBagikan, ikon = Icons.Outlined.VolunteerActivism)
            }
        }
        if (!notifikasiNyala) item(key = "notif-mati") { KartuNotifikasiMati(HomeRole.DONOR) }
        kalauSiap(isi, viewModel::cobaLagi, kerangka = { kerangkaBerandaDonatur() }) { s ->
            if (s.donasi.isEmpty()) item(key = "cara") { KartuCaraPakai(HomeRole.DONOR, onPertanyaan) }
            val berjalan = s.donasi.filter { it.berjalan }.sortedByDescending { it.urutanPenting }
            if (berjalan.isNotEmpty()) {
                item(key = "j-berjalan") { JudulBagian("Donasi berjalan", tautan = "Lihat semua", onTautan = onPangan) }
                items(berjalan.take(3), key = { "d-${it.id}" }) { d -> KartuDonasi(d) { onDonasi(d.id) } }
            }
            item(key = "j-butuh") { JudulBagian("Butuh pangan di sekitarmu", tautan = "Lihat peta", onTautan = onSekitar) }
            if (s.sekitar.isEmpty()) {
                item(key = "k-butuh") {
                    PesanKosong("Belum ada dalam $radius km", "Kamu tetap bisa berbagi. Penerima yang cocok akan diberi tahu.")
                }
            }
            items(s.sekitar.take(3), key = { "o-${it.id}" }) { o ->
                Kartu(onClick = onSekitar) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FotoOrang(o.fotoUrl, o.nama)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(o.nama, style = Title)
                            Text(o.ringkas, style = Caption)
                        }
                        LabelStatus(tulisJarak(o.jarakKm))
                    }
                }
            }
            item(key = "ringkasan") {
                Kartu(warna = LatarLembut, garis = null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Sudah sampai", style = Caption)
                            Text(tulisBerat(s.ringkasan.totalBeratGram), style = Heading3)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Berapa kali", style = Caption)
                            Text("${s.ringkasan.jumlahSelesai} kali berbagi", style = Heading3)
                        }
                    }
                }
            }
        }
    }
}

/** Satu pangan milik donatur, dengan label yang memberi tahu apa yang perlu dilakukan. */
@Composable
fun KartuDonasi(d: DonasiDto, onClick: () -> Unit) {
    KartuPangan(
        nama = d.nama,
        keterangan = "${d.jumlah}, ambil sebelum ${tulisWaktu(d.batasAmbil)}",
        fotoUrl = d.fotoUrl,
        kategori = d.kategori,
        onClick = onClick,
    ) {
        when {
            d.status == "DIHAPUS" -> LabelStatus("Dihapus pengelola", NadaLabel.MERAH)
            d.disembunyikan -> LabelStatus("Sedang diperiksa", NadaLabel.ABU)
            d.status == "DIPROSES" && d.lewatBatas() -> LabelStatus("Sudah diambil? Kabari", NadaLabel.HANGAT)
            d.status == "HABIS" -> LabelStatus("Waktu ambil habis", NadaLabel.ABU)
            d.status == "TERSEDIA" && d.permintaanMenunggu > 0 -> LabelStatus("${d.permintaanMenunggu} orang meminta", NadaLabel.HANGAT)
            d.status == "TERSEDIA" && d.lewatBatas() -> LabelStatus("Waktu ambil habis", NadaLabel.ABU)
            d.status == "TERSEDIA" -> LabelStatus("Belum diminta")
            d.status == "DIPROSES" -> LabelStatus("Akan diambil", NadaLabel.BIRU)
            d.status == "SELESAI" -> LabelStatus("Selesai")
            else -> LabelStatus("Dibatalkan", NadaLabel.ABU)
        }
    }
}

/** Masih perlu diperhatikan donatur. Yang waktunya habis tanpa peminta masuk Riwayat. */
internal val DonasiDto.berjalan get() = status == "TERSEDIA" || status == "DIPROSES"

/** Yang menunggu tindakan donatur naik ke atas: permintaan belum dijawab, lalu pengambilan yang belum ada kabarnya. */
internal val DonasiDto.urutanPenting get() = when {
    status == "TERSEDIA" && permintaanMenunggu > 0 -> 3
    status == "DIPROSES" && lewatBatas() -> 2
    status == "DIPROSES" -> 1
    else -> 0
}

internal fun DonasiDto.lewatBatas(): Boolean =
    com.sempatapps.domain.model.waktuServer(batasAmbil)?.isBefore(java.time.Instant.now()) == true
