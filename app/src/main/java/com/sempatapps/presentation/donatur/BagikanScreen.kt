package com.sempatapps.presentation.donatur

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.FlowRow
import java.time.Instant
import android.content.Context
import com.sempatapps.core.designsystem.component.PetunjukLangkah
import com.sempatapps.core.designsystem.ErrorText
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.GarisKartu
import com.sempatapps.core.designsystem.Heading2
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.LatarLembut
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.BarisCentang
import com.sempatapps.core.designsystem.component.BarisInfo
import com.sempatapps.core.designsystem.component.BottomActionPanel
import com.sempatapps.core.designsystem.component.ErrorBox
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.KepalaLayar
import com.sempatapps.core.designsystem.component.NadaLabel
import com.sempatapps.core.designsystem.component.LabelStatus
import com.sempatapps.core.designsystem.component.PilihanPil
import com.sempatapps.core.designsystem.component.PilihanRadius
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.core.designsystem.component.SempatTextField
import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.util.rememberKamera
import com.sempatapps.data.location.LokasiPengguna
import com.sempatapps.domain.model.Kategori
import com.sempatapps.domain.model.tulisWaktu
import java.time.LocalTime

/** Formulir bagikan pangan, tiga langkah pendek: pangannya, pengambilannya, lalu periksa. */
@Composable
fun BagikanScreen(viewModel: BagikanViewModel, onKeluar: () -> Unit, onPilihTempat: () -> Unit, onTerkirim: (String) -> Unit) {
    val isi by viewModel.isian.collectAsStateWithLifecycle()
    var tanyaKeluar by rememberSaveable { mutableStateOf(false) }
    val gulir = rememberScrollState()
    val mundur = {
        if (!viewModel.mundur()) {
            if (isi.nama.isBlank() && isi.foto == null) onKeluar() else tanyaKeluar = true
        }
    }
    BackHandler(onBack = mundur)
    LaunchedEffect(isi.langkah) { gulir.scrollTo(0) }

    if (isi.idTerkirim != null) {
        BackHandler(onBack = onKeluar)
        Terkirim(isi, onLihat = { onTerkirim(isi.idTerkirim!!) }, onSelesai = onKeluar)
        return
    }

    Column(Modifier.fillMaxSize().background(Canvas).imePadding()) {
        KepalaLayar("Bagikan pangan", mundur)
        Column(Modifier.weight(1f).verticalScroll(gulir).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            PetunjukLangkah(isi.langkah, 3, LANGKAH[isi.langkah - 1])
            when (isi.langkah) {
                1 -> LangkahPangan(isi, viewModel)
                2 -> LangkahAmbil(isi, viewModel, onPilihTempat)
                else -> LangkahPeriksa(isi, viewModel)
            }
            isi.galat?.let { ErrorBox("Belum berhasil", it) }
            Spacer(Modifier.height(8.dp))
        }
        BottomActionPanel {
            val kurang = isi.kurang()
            PrimaryButton(
                text = when {
                    isi.mengirim -> "Mengirim…"
                    isi.langkah == 3 -> "Bagikan sekarang"
                    else -> "Lanjut"
                },
                onClick = { if (isi.langkah == 3) viewModel.kirim() else viewModel.lanjut() },
                enabled = kurang == null && !isi.mengirim,
            )
            if (kurang != null) Text(kurang, style = Caption, textAlign = TextAlign.Center)
        }
    }

    if (tanyaKeluar) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_batalkan,
            title = "Keluar dari formulir?",
            message = "Isian yang sudah kamu tulis akan hilang.",
            secondaryText = "Lanjut isi",
            primaryText = "Ya, keluar",
            onPrimary = onKeluar,
            onDismiss = { tanyaKeluar = false },
        )
    }
}

private val LANGKAH = listOf("pangannya", "pengambilannya", "periksa lagi")

/** Pemilih jam bawaan HP. Dipakai juga waktu menambah waktu ambil di Detail pangan. */
internal fun pilihJamAmbil(context: Context, onPilih: (Instant) -> Unit) {
    val awal = LocalTime.now().plusHours(3)
    TimePickerDialog(context, { _, jam, menit -> onPilih(batasDariJam(jam, menit)) }, awal.hour, 0, true).show()
}

@Composable
private fun Bagian(judul: String, isi: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(judul, style = BodyBold, color = Ink)
        isi()
    }
}

// ---------- Langkah 1 ----------

@Composable
private fun LangkahPangan(isi: IsianDonasi, vm: BagikanViewModel) {
    val galeri = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.pilihFoto(uri) }
    val kamera = rememberKamera(vm::pilihFoto)
    val bukaGaleri = { galeri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    if (isi.disalin) {
        Kartu(warna = LatarLembut, garis = null) {
            Text("Isian yang dulu sudah disalin. Periksa jumlahnya, dan foto lagi supaya sesuai keadaan sekarang.", style = Body)
        }
    }
    Bagian("Foto (boleh dilewati)") {
        if (isi.foto == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Foto", kamera, Modifier.weight(1f), ikon = Icons.Outlined.PhotoCamera)
                SecondaryButton("Galeri", bukaGaleri, Modifier.weight(1f), ikon = Icons.Outlined.Image)
            }
            Text("Pangan yang ada fotonya lebih cepat diminta.", style = Caption)
        } else {
            AsyncImage(
                model = isi.foto,
                contentDescription = "Foto pangan",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(20.dp)),
            )
            Row {
                TautanTeks("Foto ulang", kamera)
                Spacer(Modifier.width(12.dp))
                TautanTeks("Hapus foto", vm::hapusFoto)
            }
            KartuSaranAi(isi.saranAi, vm::mintaSaranAi, kamera)
        }
    }
    Bagian("Nama pangan") {
        SempatTextField(
            value = isi.nama,
            onValueChange = { v -> vm.ubah { it.copy(nama = v.take(100)) } },
            placeholder = "Contoh: Nasi ayam",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
    Bagian("Jenisnya") {
        Kategori.entries.chunked(2).forEach { baris ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                baris.forEach { k ->
                    PilihanPil(k.nama, isi.kategori == k, { vm.ubah { it.copy(kategori = k) } }, Modifier.weight(1f).fillMaxHeight())
                }
                if (baris.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    Bagian("Banyaknya") {
        SempatTextField(
            value = isi.jumlah,
            onValueChange = { v -> vm.ubah { it.copy(jumlah = v.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(6)) } },
            placeholder = "Contoh: 10",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        // Turun ke baris berikutnya kalau tulisannya dibesarkan, bukan terpotong.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Satuan.entries.forEach { s ->
                PilihanPil(s.nama, isi.satuan == s, { vm.ubah { it.copy(satuan = s) } }, Modifier.widthIn(min = 72.dp))
            }
        }
        isi.perkiraanBerat?.let { Text(it, style = Caption) }
        if (isi.jumlah.isNotEmpty() && isi.beratGram == null) {
            Text("Isi angka antara 1 dan 1000, contoh: 10", style = Caption, color = ErrorText)
        }
    }
}

@Composable
private fun KartuSaranAi(saran: SaranAi, onMinta: () -> Unit, onFotoUlang: () -> Unit) {
    when (saran) {
        SaranAi.Belum -> Kartu(onClick = onMinta, warna = LatarLembut, garis = null) {
            BarisInfo(Icons.Default.AutoAwesome, "Minta saran AI", keterangan = "Boleh dilewati. AI membantu melihat apakah fotonya tampak layak.")
        }
        SaranAi.Memeriksa -> Kartu(warna = LatarLembut, garis = null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = Primary, strokeWidth = 3.dp, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(14.dp))
                Text("AI sedang melihat fotomu. Kamu bisa sambil mengisi yang di bawah.", style = Body)
            }
        }
        is SaranAi.TidakBisa -> Kartu {
            Text(saran.pesan, style = Body)
            TautanTeks("Coba lagi", onMinta)
        }
        is SaranAi.Ada -> {
            val (nada, judul) = when (saran.saran.hasil) {
                "TIDAK_TERLIHAT_RUSAK" -> NadaLabel.HIJAU to "Tidak terlihat rusak di foto"
                "TAMPAK_RUSAK" -> NadaLabel.MERAH to "Sepertinya ada yang rusak"
                "BUKAN_MAKANAN" -> NadaLabel.ABU to "Makanannya tidak terlihat"
                else -> NadaLabel.HANGAT to "Coba cek sekali lagi"
            }
            Kartu {
                LabelStatus("Saran AI", nada, ikon = Icons.Default.AutoAwesome)
                Text(judul, style = Title)
                if (saran.saran.alasan.isNotBlank()) Text(saran.saran.alasan, style = Body)
                if (saran.saran.saran.isNotBlank()) Text(saran.saran.saran, style = Body)
                Text("AI hanya melihat foto, tidak bisa mencium bau atau tahu rasanya. Keputusannya tetap di kamu.", style = Caption)
                if (saran.saran.hasil != "TIDAK_TERLIHAT_RUSAK") TautanTeks("Foto ulang", onFotoUlang)
            }
        }
    }
}

// ---------- Langkah 2 ----------

@Composable
private fun LangkahAmbil(isi: IsianDonasi, vm: BagikanViewModel, onPilihTempat: () -> Unit) {
    val context = LocalContext.current
    var lama by rememberSaveable { mutableStateOf<Long?>(null) }

    Bagian("Kapan dibuat atau dibeli?") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Dibuat.entries.forEach { d ->
                PilihanPil(d.teks, isi.dibuat == d, { vm.ubah { it.copy(dibuat = d) } }, Modifier.weight(1f))
            }
        }
    }
    Bagian("Paling lambat diambil") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2L, 4L, 8L).forEach { jam ->
                PilihanPil("$jam jam lagi", lama == jam, {
                    lama = jam
                    vm.pilihLama(jam)
                }, Modifier.weight(1f))
            }
        }
        SecondaryButton("Pilih jam sendiri", {
            pilihJamAmbil(context) {
                lama = null
                vm.pilihBatas(it)
            }
        }, ikon = Icons.Outlined.AccessTime)
        isi.batas?.let { Text("Bisa diambil sampai ${tulisWaktu(it)}.", style = BodyBold, color = PrimaryDark) }
    }
    Bagian("Tempat ambil") {
        Kartu {
            BarisInfo(
                Icons.Outlined.Place,
                isi.lokasi?.alamat?.ifBlank { null } ?: "Belum dipilih",
                keterangan = "Hanya terlihat oleh penerima yang kamu setujui",
                tautan = if (isi.lokasi == null) "Pilih" else "Ubah",
                onTautan = onPilihTempat,
            )
        }
        SempatTextField(
            value = isi.lokasi?.patokan.orEmpty(),
            onValueChange = { v -> vm.ubah { it.copy(lokasi = it.lokasi?.copy(patokan = v.take(255))) } },
            placeholder = "Patokan, contoh: sebelah masjid",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
    Bagian("Catatan (boleh kosong)") {
        SempatTextField(
            value = isi.catatan,
            onValueChange = { v -> vm.ubah { it.copy(catatan = v.take(300)) } },
            placeholder = "Contoh: pedas, mengandung kacang",
            singleLine = false,
            minHeight = 84.dp,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
    Surface(shape = RoundedCornerShape(20.dp), color = Color.White, border = BorderStroke(1.dp, GarisKartu)) {
        Column(Modifier.padding(16.dp)) {
            Text("Pastikan dulu", style = Title)
            BarisCentang("Masih layak dimakan: tidak basi dan tidak berjamur", isi.masihLayak, { v -> vm.ubah { it.copy(masihLayak = v) } })
            BarisCentang("Belum lewat tanggal kedaluwarsa", isi.belumKedaluwarsa, { v -> vm.ubah { it.copy(belumKedaluwarsa = v) } })
            BarisCentang("Disimpan di tempat bersih dan tertutup", isi.disimpanBersih, { v -> vm.ubah { it.copy(disimpanBersih = v) } })
        }
    }
}

// ---------- Langkah 3 ----------

@Composable
private fun LangkahPeriksa(isi: IsianDonasi, vm: BagikanViewModel) {
    Kartu {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isi.foto != null) {
                AsyncImage(isi.foto, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)))
            } else {
                Image(painterResource((isi.kategori ?: Kategori.LAINNYA).gambar), contentDescription = null, modifier = Modifier.size(72.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(isi.nama, style = Heading3)
                Text("${isi.jumlahTertulis}, ${isi.kategori?.nama}", style = Body)
            }
        }
        BarisInfo(Icons.Outlined.Schedule, "Diambil sebelum ${isi.batas?.let { tulisWaktu(it) }}", keterangan = "Dibuat ${isi.dibuat?.teks?.lowercase()}")
        BarisInfo(Icons.Outlined.Place, isi.lokasi?.alamat.orEmpty(), keterangan = isi.lokasi?.patokan?.ifBlank { null }?.let { "Patokan: $it" })
        if (isi.catatan.isNotBlank()) Text(isi.catatan, style = Body)
    }
    Bagian("Tawarkan sampai sejauh apa?") {
        PilihanRadius(LokasiPengguna.PILIHAN_RADIUS, isi.radiusKm, { km -> vm.ubah { it.copy(radiusKm = km) } })
        Text("Penerima dalam ${isi.radiusKm} km dari tempat ambil bisa melihat dan memintanya.", style = Caption)
    }
}

// ---------- Terkirim ----------

@Composable
private fun Terkirim(isi: IsianDonasi, onLihat: () -> Unit, onSelesai: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Canvas)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.drawable.popup_donation_success), contentDescription = null, modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp))
            Text("Pangan sudah dibagikan", style = Heading2, textAlign = TextAlign.Center)
            Text("${isi.nama} sekarang terlihat oleh penerima dalam ${isi.radiusKm} km. Kami kabari begitu ada yang meminta.", style = Body, textAlign = TextAlign.Center)
        }
        BottomActionPanel {
            PrimaryButton("Lihat pangannya", onLihat)
            SecondaryButton("Kembali ke Beranda", onSelesai)
        }
    }
}
