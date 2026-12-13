package com.sempatapps.presentation.umum

import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.designsystem.component.KerangkaKepalaChat
import com.sempatapps.core.designsystem.component.kerangkaChat
import com.sempatapps.core.designsystem.component.kerangkaOrang
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.ErrorText
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.LatarLembut
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.PrimaryLightHover
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.BackButton
import com.sempatapps.core.designsystem.component.FotoOrang
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.NadaLabel
import com.sempatapps.core.designsystem.component.PesanKosong
import com.sempatapps.core.designsystem.component.PilihanPil
import com.sempatapps.core.designsystem.component.SempatTextField
import com.sempatapps.core.designsystem.component.kalauSiap
import com.sempatapps.core.util.telepon
import com.sempatapps.data.local.SessionStore
import com.sempatapps.data.remote.IsiPercakapanDto
import com.sempatapps.data.remote.PercakapanDto
import com.sempatapps.data.remote.PesanDto
import com.sempatapps.data.repository.Muat
import com.sempatapps.data.repository.SempatRepository
import com.sempatapps.data.repository.isiAtauNull
import com.sempatapps.data.repository.muat
import com.sempatapps.data.repository.pesanPengguna
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.domain.model.berapaLama
import com.sempatapps.domain.model.jam
import com.sempatapps.navigation.ChatRoute
import com.sempatapps.push.LayarTerbuka
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------- Daftar percakapan ----------

@HiltViewModel
class DaftarChatViewModel @Inject constructor(private val repository: SempatRepository) : ViewModel() {
    private val _daftar = MutableStateFlow<Muat<List<PercakapanDto>>>(Muat.Memuat)
    val daftar = _daftar.asStateFlow()

    suspend fun segarkanTerus() {
        while (true) {
            _daftar.muat { repository.pakai { daftarChat(it) } }
            delay(8_000)
        }
    }

    fun muatUlang() {
        viewModelScope.launch { _daftar.muat { repository.pakai { daftarChat(it) } } }
    }
}

@Composable
fun DaftarChatScreen(onKembali: () -> Unit, onBuka: (String) -> Unit, viewModel: DaftarChatViewModel = hiltViewModel()) {
    val daftar by viewModel.daftar.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.segarkanTerus() } }

    LayarSempat("Chat", onKembali) {
        kalauSiap(daftar, viewModel::muatUlang, kerangka = { kerangkaOrang(jumlah = 4) }) { percakapan ->
            if (percakapan.isEmpty()) {
                item {
                    PesanKosong("Belum ada chat", "Chat terbuka setelah sebuah permintaan pangan disetujui, supaya kalian bisa janjian waktu ambil.")
                }
            }
            items(percakapan, key = { it.pengajuanId }) { p ->
                Kartu(onClick = { onBuka(p.pengajuanId) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FotoOrang(p.fotoLawan, p.namaLawan, ukuran = 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.namaLawan, style = Title)
                            Text(
                                p.pesanTerakhir ?: "Soal ${p.namaPangan}",
                                style = if (p.belumDibaca > 0) BodyBold else Body,
                                color = Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(berapaLama(p.waktuTerakhir), style = Caption)
                        }
                        if (p.belumDibaca > 0) LabelStatus("${p.belumDibaca} baru", NadaLabel.HANGAT)
                    }
                }
            }
        }
    }
}

// ---------- Satu percakapan ----------

@HiltViewModel
class ChatViewModel @Inject constructor(
    simpanan: SavedStateHandle,
    private val repository: SempatRepository,
    private val sessions: SessionStore,
) : ViewModel() {
    val pengajuanId: String = simpanan.toRoute<ChatRoute>().id

    private val _isi = MutableStateFlow<Muat<IsiPercakapanDto>>(Muat.Memuat)
    val isi = _isi.asStateFlow()

    private val _peran = MutableStateFlow(HomeRole.RECIPIENT)
    val peran = _peran.asStateFlow()

    private val _mengirim = MutableStateFlow(false)
    val mengirim = _mengirim.asStateFlow()

    private val _galat = MutableStateFlow<String?>(null)
    val galat = _galat.asStateFlow()

    init {
        viewModelScope.launch { sessions.ambil()?.let { _peran.value = it.peran } }
    }

    /** Pesan baru diambil tiap beberapa detik selama layar terbuka. Di luar itu datang lewat push. */
    suspend fun segarkanTerus() {
        while (true) {
            muatUlang()
            delay(JEDA_MS)
        }
    }

    suspend fun muatUlang() = _isi.muat { repository.pakai { bukaChat(it, pengajuanId) } }

    fun cobaLagi() {
        viewModelScope.launch { muatUlang() }
    }

    fun kirim(teks: String, selesai: () -> Unit) {
        val bersih = teks.trim()
        if (bersih.isEmpty() || _mengirim.value) return
        _mengirim.value = true
        _galat.value = null
        viewModelScope.launch {
            try {
                val pesan = repository.pakai { kirimPesan(it, pengajuanId, bersih) }
                _isi.update { lama ->
                    val data = lama.isiAtauNull ?: return@update lama
                    if (data.pesan.any { it.id == pesan.id }) lama else Muat.Siap(data.copy(pesan = data.pesan + pesan))
                }
                selesai()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Tulisannya tetap ada di kolom, jadi tinggal tekan kirim lagi.
                _galat.value = "Belum terkirim. ${e.pesanPengguna()}"
            } finally {
                _mengirim.value = false
            }
        }
    }

    private companion object {
        const val JEDA_MS = 3_000L
    }
}

private val BALASAN_PENERIMA = listOf("Saya berangkat sekarang", "Saya sudah di lokasi", "Patokannya di mana, ya?", "Terima kasih banyak")
private val BALASAN_DONATUR = listOf("Silakan datang", "Pangannya sudah siap", "Kira-kira jam berapa?", "Sama-sama")

@Composable
fun ChatScreen(onKembali: () -> Unit, onLapor: (String) -> Unit, viewModel: ChatViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val isi by viewModel.isi.collectAsStateWithLifecycle()
    val peran by viewModel.peran.collectAsStateWithLifecycle()
    val mengirim by viewModel.mengirim.collectAsStateWithLifecycle()
    val galat by viewModel.galat.collectAsStateWithLifecycle()
    var tulisan by rememberSaveable { mutableStateOf("") }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val daftar = rememberLazyListState()
    val data = isi.isiAtauNull
    val pesan = data?.pesan.orEmpty()

    LaunchedEffect(Unit) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.segarkanTerus() }
    }
    // Selama percakapan ini terbuka, notifikasinya tidak dimunculkan.
    DisposableEffect(Unit) {
        LayarTerbuka.tujuan = "chat:${viewModel.pengajuanId}"
        onDispose { LayarTerbuka.tujuan = null }
    }
    LaunchedEffect(pesan.size) { if (pesan.isNotEmpty()) daftar.animateScrollToItem(0) }

    Column(Modifier.fillMaxSize().background(Canvas).imePadding()) {
        Surface(color = Canvas, shadowElevation = 2.dp) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton(onKembali)
                Spacer(Modifier.width(12.dp))
                if (data != null) {
                    FotoOrang(data.percakapan.fotoLawan, data.percakapan.namaLawan, ukuran = 46.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(data.percakapan.namaLawan, style = Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(data.percakapan.namaPangan, style = Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    // Akun yang sudah dihapus tidak punya nomor lagi.
                    if (data.percakapan.noHpLawan.isNotBlank()) FilledIconButton(
                        onClick = { telepon(context, data.percakapan.noHpLawan) },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = PrimaryLightHover, contentColor = Primary),
                        modifier = Modifier.size(48.dp),
                    ) { Icon(Icons.Outlined.Call, contentDescription = "Telepon ${data.percakapan.namaLawan}") }
                } else if (isi is Muat.Memuat) {
                    KerangkaKepalaChat(Modifier.weight(1f))
                } else {
                    Text("Chat", style = Title)
                }
            }
        }

        LazyColumn(
            state = daftar,
            reverseLayout = true, // pesan terbaru selalu menempel di bawah
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
        ) {
            kalauSiap(isi, viewModel::cobaLagi, kerangka = { kerangkaChat() }) { s ->
                items(s.pesan.asReversed(), key = { it.id }) { Gelembung(it) }
                item(key = "awal") {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LatarLembut).padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "Janjian waktu dan tempat ambil di sini. Jangan kirim uang atau kode dari WhatsApp ke siapa pun. Semua pangan di SemPat gratis.",
                            style = Caption,
                            textAlign = TextAlign.Center,
                        )
                        TautanTeks("Laporkan orang ini", { onLapor(viewModel.pengajuanId) })
                    }
                }
            }
        }

        Surface(color = Color.White, shadowElevation = 6.dp) {
            Column(Modifier.navigationBarsPadding().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (galat != null) Text(galat!!, style = Body, color = ErrorText, modifier = Modifier.padding(horizontal = 16.dp))
                // Balasan siap pakai: cukup sekali tekan, tidak perlu mengetik.
                if (tulisan.isEmpty()) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(if (peran == HomeRole.DONOR) BALASAN_DONATUR else BALASAN_PENERIMA) { teks ->
                            PilihanPil(teks, dipilih = false, onClick = { viewModel.kirim(teks) {} })
                        }
                    }
                }
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.Bottom) {
                    SempatTextField(
                        value = tulisan,
                        onValueChange = { tulisan = it.take(1000) },
                        placeholder = "Tulis pesan",
                        singleLine = false,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.weight(1f).heightIn(max = 140.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    FilledIconButton(
                        onClick = { viewModel.kirim(tulisan) { tulisan = "" } },
                        enabled = tulisan.isNotBlank() && !mengirim && data != null,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Primary, contentColor = Color.White),
                        modifier = Modifier.size(56.dp),
                    ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim pesan") }
                }
            }
        }
    }
}

@Composable
private fun Gelembung(pesan: PesanDto) {
    val bentuk = if (pesan.dariSaya) RoundedCornerShape(20.dp, 20.dp, 5.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 5.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = if (pesan.dariSaya) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier
                .widthIn(max = 300.dp)
                .clip(bentuk)
                .background(if (pesan.dariSaya) Primary else AbuPesan)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(pesan.isi, style = Body, color = if (pesan.dariSaya) Color.White else Ink)
            Text(
                jam(pesan.dibuatPada) + if (pesan.dariSaya) (if (pesan.dibaca) " · Dibaca" else " · Terkirim") else "",
                style = Caption,
                color = if (pesan.dariSaya) PrimaryLightHover else Caption.color,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

private val AbuPesan = com.sempatapps.core.designsystem.AbuLatar
