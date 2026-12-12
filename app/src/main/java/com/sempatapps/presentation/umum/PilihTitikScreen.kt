package com.sempatapps.presentation.umum

import com.sempatapps.core.designsystem.component.AlasStatus
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.ErrorText
import com.sempatapps.core.designsystem.GarisIsian
import com.sempatapps.core.designsystem.Placeholder
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.SecondaryDark
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.BackButton
import com.sempatapps.core.designsystem.component.BottomActionPanel
import com.sempatapps.core.designsystem.component.Peta3D
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.PusatMedan
import com.sempatapps.core.designsystem.component.rememberKendaliPeta
import com.sempatapps.core.util.bukaPengaturanLokasi
import com.sempatapps.core.util.rememberMintaLokasi
import com.sempatapps.data.location.AlamatGeocoder
import com.sempatapps.data.location.AlamatTitik
import com.sempatapps.data.location.Koordinat
import com.sempatapps.data.location.LokasiPengguna
import com.sempatapps.data.location.jarakMeter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Titik di peta beserta alamatnya. */
data class TitikTerpilih(val titik: Koordinat, val alamat: AlamatTitik)

@HiltViewModel
class PilihTitikViewModel @Inject constructor(
    private val lokasi: LokasiPengguna,
    private val geocoder: AlamatGeocoder,
) : ViewModel() {
    /** Ke mana peta disuruh terbang. */
    private val _tujuan = MutableStateFlow<Koordinat?>(null)
    val tujuan = _tujuan.asStateFlow()

    private val _gps = MutableStateFlow<Koordinat?>(null)
    val gps = _gps.asStateFlow()

    private val _terpilih = MutableStateFlow<TitikTerpilih?>(null)
    val terpilih = _terpilih.asStateFlow()

    private val _pesan = MutableStateFlow<String?>(null)
    val pesan = _pesan.asStateFlow()

    val gpsMati get() = lokasi.adaIzin() && !lokasi.gpsNyala()

    private var pencarian: Job? = null

    fun keLokasiSaya() {
        viewModelScope.launch {
            _pesan.value = null
            val titik = lokasi.sekarang()
            _gps.value = titik
            if (titik != null) _tujuan.value = titik else _pesan.value = "Lokasimu belum ketemu. Geser peta atau cari alamatnya."
        }
    }

    fun cari(teks: String) {
        if (teks.isBlank()) return
        viewModelScope.launch {
            _pesan.value = "Mencari…"
            val hasil = geocoder.cari(teks, dekat = _terpilih.value?.titik ?: _gps.value)
            _pesan.value = if (hasil == null) "Tidak ketemu. Coba nama jalan dan kotanya, atau geser peta." else null
            if (hasil != null) _tujuan.value = hasil
        }
    }

    /** Dipanggil setiap peta berhenti digeser. Alamatnya baru ditanyakan setelah peta diam sebentar. */
    fun petaBerhenti(titik: Koordinat) {
        val lama = _terpilih.value
        if (lama != null && jarakMeter(lama.titik, titik) < 4) return
        pencarian?.cancel()
        _terpilih.value = null
        pencarian = viewModelScope.launch {
            delay(500)
            val alamat = geocoder.alamatDari(titik.latitude, titik.longitude)
            // Tanpa internet alamatnya tidak ketemu, tetapi titiknya sendiri tetap benar.
            _terpilih.value = TitikTerpilih(titik, alamat ?: AlamatTitik("Titik di peta", ""))
        }
    }
}

/**
 * Pilih alamat di peta. Peta langsung terbang ke posisi HP, pengguna tinggal menggeser sampai
 * pinnya pas. Dipakai waktu daftar, di profil, dan waktu menentukan tempat ambil.
 *
 * @param awal titik yang sudah dipilih sebelumnya; null = mulai dari posisi HP.
 */
@Composable
fun PilihTitikScreen(
    judul: String,
    awal: Koordinat?,
    onKembali: () -> Unit,
    onPilih: (TitikTerpilih) -> Unit,
    viewModel: PilihTitikViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val fokus = LocalFocusManager.current
    val tujuan by viewModel.tujuan.collectAsStateWithLifecycle()
    val gps by viewModel.gps.collectAsStateWithLifecycle()
    val terpilih by viewModel.terpilih.collectAsStateWithLifecycle()
    val pesan by viewModel.pesan.collectAsStateWithLifecycle()
    var teks by rememberSaveable { mutableStateOf("") }
    var sudahMulai by rememberSaveable { mutableStateOf(false) }
    val kendali = rememberKendaliPeta()
    val minta = rememberMintaLokasi { boleh -> if (boleh) viewModel.keLokasiSaya() }

    LaunchedEffect(Unit) {
        if (awal == null && !sudahMulai) minta()
        sudahMulai = true
    }
    LaunchedEffect(tujuan, kendali.siap) { tujuan?.let { kendali.ke(it, 17.0) } }

    Box(Modifier.fillMaxSize()) {
        Peta3D(
            pusat = awal ?: PusatMedan,
            kendali = kendali,
            zoomAwal = if (awal != null) 17.0 else 12.5,
            lokasiSaya = gps,
            onPusatBerubah = viewModel::petaBerhenti,
            modifier = Modifier.fillMaxSize().padding(bottom = 150.dp),
        )
        // Ujung pin tepat di tengah peta.
        Box(Modifier.fillMaxSize().padding(bottom = 150.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.LocationOn, contentDescription = null, tint = SecondaryDark, modifier = Modifier.offset(y = (-26).dp).size(60.dp))
        }

        AlasStatus()
        Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton(onKembali)
                Spacer(Modifier.width(12.dp))
                Surface(shape = RoundedCornerShape(24.dp), color = Color.White.copy(alpha = 0.94f), shadowElevation = 2.dp) {
                    Text(judul, style = Title, modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp))
                }
            }
            val kirim = {
                fokus.clearFocus()
                viewModel.cari(teks)
            }
            OutlinedTextField(
                value = teks,
                onValueChange = { teks = it },
                placeholder = { Text("Cari jalan atau tempat", style = Body, color = Placeholder) },
                textStyle = Body,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = Primary,
                    unfocusedBorderColor = GarisIsian,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { kirim() }),
                trailingIcon = { IconButton(onClick = kirim) { Icon(Icons.Default.Search, contentDescription = "Cari", tint = Primary) } },
                modifier = Modifier.fillMaxWidth(),
            )
            if (pesan != null) {
                Surface(shape = RoundedCornerShape(12.dp), color = Color.White) {
                    Text(pesan!!, style = Body, color = ErrorText, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).imePadding(), horizontalAlignment = Alignment.End) {
            TombolLokasiSaya(
                aktif = false,
                onClick = { if (viewModel.gpsMati) bukaPengaturanLokasi(context) else minta() },
                modifier = Modifier.padding(end = 20.dp, bottom = 44.dp),
            )
            BottomActionPanel {
                Text(terpilih?.alamat?.teks ?: "Mencari nama tempat…", style = Title, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Text("Geser peta sampai pin pas di tempatnya.", style = Caption, modifier = Modifier.fillMaxWidth())
                PrimaryButton("Pakai tempat ini", { terpilih?.let(onPilih) }, enabled = terpilih != null)
            }
        }
    }
}
