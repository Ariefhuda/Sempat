package com.sempatapps.presentation.penerima

import kotlinx.coroutines.flow.drop
import com.sempatapps.core.designsystem.HangatTua
import com.sempatapps.core.designsystem.HangatLatar
import androidx.compose.material.icons.outlined.HourglassEmpty
import com.sempatapps.presentation.umum.rememberNotifikasiNyala
import com.sempatapps.presentation.umum.KartuNotifikasiMati
import com.sempatapps.presentation.umum.KartuCaraPakai
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.core.designsystem.component.kerangkaPangan
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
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
import com.sempatapps.core.designsystem.InfoLatar
import com.sempatapps.core.designsystem.InfoTua
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.LatarLembut
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.FotoOrang
import com.sempatapps.core.designsystem.component.JudulBagian
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.KartuPangan
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.NadaLabel
import com.sempatapps.core.designsystem.component.PesanKosong
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.core.designsystem.component.kalauSiap
import com.sempatapps.data.location.LokasiPengguna
import com.sempatapps.data.location.PencariTitik
import com.sempatapps.data.remote.DonasiDto
import com.sempatapps.data.remote.KebutuhanDto
import com.sempatapps.data.remote.PengajuanDto
import com.sempatapps.data.repository.Muat
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.isiAtauNull
import com.sempatapps.data.repository.muat
import com.sempatapps.domain.model.Kategori
import com.sempatapps.domain.model.sisaWaktuMendesak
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

data class IsiBerandaPenerima(
    val pangan: List<DonasiDto>,
    val siapDiambil: List<PengajuanDto>,
    val menunggu: List<PengajuanDto>,
    /** false = belum pernah meminta apa pun, jadi cara pakainya ditampilkan. */
    val pernahMinta: Boolean,
    val kebutuhan: KebutuhanDto?,
    val notifikasiBaru: Int,
    val chatBaru: Int,
)

@HiltViewModel
class BerandaPenerimaViewModel @Inject constructor(
    private val repository: SempatRepository,
    private val lokasi: LokasiPengguna,
    private val pencari: PencariTitik,
) : ViewModel() {
    val radiusKm = lokasi.radiusKm.stateIn(viewModelScope, SharingStarted.Eagerly, 3)
    val titik = pencari.terakhir

    private val _isi = MutableStateFlow<Muat<IsiBerandaPenerima>>(Muat.Memuat)
    val isi = _isi.asStateFlow()

    init {
        viewModelScope.launch { pencari.diganti.drop(1).collect { muatUlang() } }
    }

    suspend fun muatUlang() {
        val titik = runCatching { pencari.perbarui() }.getOrNull()?.titik
        val km = lokasi.radiusKm.first()
        _isi.muat {
            repository.pakai { t ->
                val permintaan = permintaanSaya(t)
                IsiBerandaPenerima(
                    pangan = donasiTerdekat(t, titik?.latitude, titik?.longitude, km),
                    siapDiambil = permintaan.filter { it.status == "DISETUJUI" },
                    menunggu = permintaan.filter { it.status == "MENUNGGU" },
                    pernahMinta = permintaan.isNotEmpty(),
                    kebutuhan = kebutuhanSaya(t),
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
fun BerandaPenerimaScreen(
    nama: String,
    onPangan: (String) -> Unit,
    onCari: (Kategori?) -> Unit,
    onPeta: () -> Unit,
    onPengambilan: (String) -> Unit,
    onKebutuhan: () -> Unit,
    onNotifikasi: () -> Unit,
    onChat: () -> Unit,
    onPertanyaan: () -> Unit,
    onUbahAlamat: () -> Unit,
    viewModel: BerandaPenerimaViewModel = hiltViewModel(),
) {
    val isi by viewModel.isi.collectAsStateWithLifecycle()
    val radius by viewModel.radiusKm.collectAsStateWithLifecycle()
    val titik by viewModel.titik.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.muatUlang() } }
    val jumlah = isi.isiAtauNull?.pangan?.size
    val notifikasiNyala = rememberNotifikasiNyala()

    LayarBeranda(
        gelap = false,
        kepala = {
            KepalaBeranda(
                gelap = false,
                nama = nama,
                judul = if (jumlah != null && jumlah > 0) "Ada $jumlah pangan di dekatmu" else "Cari pangan di dekatmu",
                gambar = R.drawable.recipient_hero,
                titik = titik,
                keterangan = "Pangan dalam $radius km",
                notifikasiBaru = isi.isiAtauNull?.notifikasiBaru ?: 0,
                onNotifikasi = onNotifikasi,
                chatBaru = isi.isiAtauNull?.chatBaru ?: 0,
                onChat = onChat,
                onUbahAlamat = onUbahAlamat,
            )
        },
    ) {
        if (!notifikasiNyala) item(key = "notif-mati") { KartuNotifikasiMati(HomeRole.RECIPIENT) }
        kalauSiap(isi, viewModel::cobaLagi, kerangka = { kerangkaPangan(judul = true) }) { s ->
            items(s.siapDiambil, key = { "s-${it.id}" }) { p ->
                Kartu(onClick = { onPengambilan(p.id) }, warna = InfoLatar, garis = null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = InfoTua, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Ambil ${p.donasi?.nama.orEmpty()}", style = Title)
                            Text("Sebelum ${p.donasi?.batasAmbil?.let(::tulisWaktu) ?: "-"}. Permintaanmu sudah disetujui.", style = Body)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = InfoTua)
                    }
                }
            }
            items(s.menunggu, key = { "m-${it.id}" }) { p ->
                Kartu(onClick = { onPengambilan(p.id) }, warna = HangatLatar, garis = null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.HourglassEmpty, contentDescription = null, tint = HangatTua, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.donasi?.nama ?: "Permintaanmu", style = Title)
                            Text("Menunggu jawaban donatur. Belum perlu berangkat.", style = Body)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = HangatTua)
                    }
                }
            }
            if (!s.pernahMinta) item(key = "cara") { KartuCaraPakai(HomeRole.RECIPIENT, onPertanyaan) }
            item(key = "j-dekat") { JudulBagian("Terdekat darimu", tautan = "Lihat semua", onTautan = { onCari(null) }) }
            if (s.pangan.isEmpty()) {
                item(key = "kosong") {
                    PesanKosong("Belum ada pangan dalam $radius km", "Coba cari lebih jauh, atau tulis kebutuhanmu di bawah.", tombol = "Cari lebih jauh", onTombol = { onCari(null) })
                }
            }
            items(s.pangan.take(3), key = { "p-${it.id}" }) { d -> KartuPanganTersedia(d) { onPangan(d.id) } }
            item(key = "peta") {
                SecondaryButton("Lihat di peta", onPeta, ikon = Icons.Outlined.Map)
            }
        }
        item(key = "j-kategori") { JudulBagian("Cari per jenis") }
        items(Kategori.entries.filter { it != Kategori.LAINNYA }.chunked(2), key = { "k-${it.first().name}" }) { baris ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                baris.forEach { k ->
                    Kartu(Modifier.weight(1f).fillMaxHeight(), onClick = { onCari(k) }) {
                        Image(painterResource(k.gambar), contentDescription = null, modifier = Modifier.size(52.dp))
                        Text(k.nama, style = BodyBold, color = Ink)
                    }
                }
            }
        }
        item(key = "kebutuhan") {
            val k = isi.isiAtauNull?.kebutuhan?.takeIf { it.aktif }
            Kartu(warna = LatarLembut, garis = null) {
                if (k == null) {
                    Text("Belum ada yang cocok?", style = Title)
                    Text("Tulis kebutuhanmu supaya donatur di sekitar bisa melihatnya.", style = Body)
                    SecondaryButton("Tulis kebutuhan", onKebutuhan)
                } else {
                    Text("Kebutuhanmu sedang dilihat donatur", style = Title)
                    Text("${k.kategori} untuk ${k.jumlahOrang} orang", style = Body)
                    SecondaryButton("Ubah kebutuhan", onKebutuhan)
                }
            }
        }
    }
}

/** Pangan yang bisa diminta: jarak dan siapa pemberinya. Yang hampir habis waktunya diberi label jingga. */
@Composable
fun KartuPanganTersedia(d: DonasiDto, onClick: () -> Unit) {
    KartuPangan(d.nama, "${d.jumlah}, ambil sebelum ${tulisWaktu(d.batasAmbil)}", d.fotoUrl, d.kategori, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            d.jarakKm?.let { LabelStatus(tulisJarak(it)) }
            sisaWaktuMendesak(d.batasAmbil)?.let { LabelStatus(it, NadaLabel.HANGAT) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FotoOrang(d.fotoDonatur, d.namaDonatur, ukuran = 26.dp)
            Spacer(Modifier.width(8.dp))
            Text(d.namaDonatur, style = Body, maxLines = 1)
        }
    }
}
