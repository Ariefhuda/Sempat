package com.sempatapps.core.designsystem.component

import androidx.compose.foundation.layout.imePadding
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.sempatapps.core.designsystem.AbuLatar
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.ErrorSurface
import com.sempatapps.core.designsystem.BahayaTua
import com.sempatapps.core.designsystem.GarisIsian
import com.sempatapps.core.designsystem.GarisKartu
import com.sempatapps.core.designsystem.HangatLatar
import com.sempatapps.core.designsystem.HangatTua
import com.sempatapps.core.designsystem.Heading2
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.InfoLatar
import com.sempatapps.core.designsystem.InfoTua
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.LatarLembut
import com.sempatapps.core.designsystem.Muted
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.PrimaryLightHover
import com.sempatapps.core.designsystem.Title
import com.sempatapps.data.remote.alamatFoto
import com.sempatapps.data.repository.Muat
import com.sempatapps.domain.model.Kategori
import com.sempatapps.domain.model.inisial

private val BentukKartu = RoundedCornerShape(20.dp)

// ---------- Kerangka layar ----------

/**
 * Kerangka layar yang dibuka dari layar lain: tombol kembali dan judul di atas, isi bisa digulir,
 * dan tombol utamanya menempel di bawah supaya selalu terjangkau jempol.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayarSempat(
    judul: String,
    onKembali: (() -> Unit)?,
    modifier: Modifier = Modifier,
    bawah: (@Composable ColumnScope.() -> Unit)? = null,
    kanan: (@Composable () -> Unit)? = null,
    sedangMemuat: Boolean = false,
    onMuatUlang: (() -> Unit)? = null,
    isi: LazyListScope.() -> Unit,
) {
    Scaffold(
        modifier = modifier.imePadding(),
        containerColor = Canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KepalaLayar(judul, onKembali, kanan) },
        bottomBar = { if (bawah != null) BottomActionPanel(content = bawah) },
    ) { padding ->
        val daftar = @Composable {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = isi,
            )
        }
        // Tanpa tombol bawah, isi berhenti di atas tombol navigasi HP supaya tidak bertumpuk.
        Box(Modifier.fillMaxSize().padding(padding).then(if (bawah == null) Modifier.navigationBarsPadding() else Modifier)) {
            if (onMuatUlang != null) {
                PullToRefreshBox(isRefreshing = sedangMemuat, onRefresh = onMuatUlang, modifier = Modifier.fillMaxSize()) { daftar() }
            } else {
                daftar()
            }
        }
    }
}

@Composable
fun KepalaLayar(judul: String, onKembali: (() -> Unit)?, kanan: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onKembali != null) {
            BackButton(onBackClick = onKembali)
            Spacer(Modifier.width(14.dp))
        }
        Text(judul, style = Heading2, color = Ink, modifier = Modifier.weight(1f).semantics { heading() })
        kanan?.invoke()
    }
}

// ---------- Kartu ----------

@Composable
fun Kartu(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    warna: Color = Color.White,
    garis: Color? = GarisKartu,
    isi: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(BentukKartu)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        shape = BentukKartu,
        color = warna,
        border = garis?.let { BorderStroke(1.dp, it) },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = isi)
    }
}

/** Judul bagian di dalam layar, dengan tautan opsional di kanannya ("Lihat semua"). */
@Composable
fun JudulBagian(teks: String, modifier: Modifier = Modifier, tautan: String? = null, onTautan: () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(teks, style = Heading3, modifier = Modifier.weight(1f).semantics { heading() })
        if (tautan != null) TautanTeks(tautan, onTautan)
    }
}

@Composable
fun TautanTeks(teks: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        teks,
        style = BodyBold,
        color = PrimaryDark,
        textDecoration = TextDecoration.Underline,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
    )
}

/** Baris ikon + judul + penjelasan, dipakai di dalam kartu. */
@Composable
fun BarisInfo(
    ikon: ImageVector,
    judul: String,
    modifier: Modifier = Modifier,
    keterangan: String? = null,
    tautan: String? = null,
    onTautan: () -> Unit = {},
) {
    // Seluruh baris bisa ditekan, bukan cuma tulisan tautannya.
    val tekan = if (tautan != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onTautan) else Modifier
    Row(modifier.fillMaxWidth().then(tekan), verticalAlignment = Alignment.CenterVertically) {
        Icon(ikon, contentDescription = null, tint = PrimaryDark, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(judul, style = BodyBold, color = Ink)
            if (!keterangan.isNullOrBlank()) Text(keterangan, style = Caption)
        }
        if (tautan != null) TautanTeks(tautan, onTautan)
    }
}

// ---------- Label status ----------

enum class NadaLabel(val latar: Color, val teks: Color) {
    HIJAU(PrimaryLightHover, PrimaryDark),
    BIRU(InfoLatar, InfoTua),
    HANGAT(HangatLatar, HangatTua),
    MERAH(ErrorSurface, BahayaTua),
    ABU(AbuLatar, Muted),
}

@Composable
fun LabelStatus(teks: String, nada: NadaLabel = NadaLabel.HIJAU, modifier: Modifier = Modifier, ikon: ImageVector? = null) {
    Row(
        modifier.clip(CircleShape).background(nada.latar).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ikon != null) {
            Icon(ikon, contentDescription = null, tint = nada.teks, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(teks, style = BodyBold.copy(fontSize = 15.sp, lineHeight = 20.sp), color = nada.teks)
    }
}

// ---------- Pilihan ----------

/** Tombol pilihan (jarak, jenis pangan, satuan). Yang dipilih berwarna penuh, bukan hanya garisnya. */
@Composable
fun PilihanPil(teks: String, dipilih: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bentuk = RoundedCornerShape(24.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(bentuk)
            .background(if (dipilih) Primary else Color.White)
            .border(1.5.dp, if (dipilih) Primary else GarisIsian, bentuk)
            .selectable(selected = dipilih, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Text(teks, style = BodyBold, color = if (dipilih) Color.White else PrimaryDark, textAlign = TextAlign.Center)
    }
}

/** Baris tombol jarak 1/3/5/10 km. */
@Composable
fun PilihanRadius(pilihan: List<Int>, dipilih: Int, onPilih: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        pilihan.forEach { km -> PilihanPil("$km km", km == dipilih, { onPilih(km) }, Modifier.weight(1f)) }
    }
}

/** Baris yang bisa dicentang. Seluruh barisnya bisa ditekan, bukan cuma kotaknya. */
@Composable
fun BarisCentang(teks: String, dicentang: Boolean, onUbah: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = dicentang, role = Role.Checkbox) { onUbah(!dicentang) }
            .heightIn(min = 52.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val bentuk = RoundedCornerShape(7.dp)
        Box(
            Modifier
                .size(28.dp)
                .clip(bentuk)
                .background(if (dicentang) Primary else Color.White)
                .border(2.dp, if (dicentang) Primary else GarisIsian, bentuk),
            contentAlignment = Alignment.Center,
        ) {
            if (dicentang) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(teks, style = Body, modifier = Modifier.weight(1f))
    }
}

// ---------- Foto ----------

/** Foto pangan; tanpa foto yang tampil gambar kategorinya. */
@Composable
fun FotoPangan(url: String?, kategori: String, modifier: Modifier = Modifier) {
    val bentuk = RoundedCornerShape(14.dp)
    val bawaan = @Composable {
        Box(Modifier.fillMaxSize().background(LatarLembut), contentAlignment = Alignment.Center) {
            Image(painterResource(Kategori.dari(kategori).gambar), contentDescription = null, modifier = Modifier.padding(14.dp).size(64.dp))
        }
    }
    Box(modifier.clip(bentuk)) {
        if (url == null) {
            bawaan()
        } else {
            SubcomposeAsyncImage(
                model = alamatFoto(url),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                loading = { Box(Modifier.fillMaxSize().background(AbuLatar)) },
                error = { bawaan() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Foto profil orang lain; tanpa foto yang tampil inisial namanya. */
@Composable
fun FotoOrang(url: String?, nama: String, modifier: Modifier = Modifier, ukuran: Dp = 52.dp) {
    val bawaan = @Composable {
        Box(Modifier.fillMaxSize().background(warnaInisial(nama)), contentAlignment = Alignment.Center) {
            Text(inisial(nama), style = Title.copy(fontSize = (ukuran.value * 0.36f).sp), color = Color.White)
        }
    }
    Box(modifier.size(ukuran).clip(CircleShape).border(1.dp, GarisKartu, CircleShape)) {
        if (url == null) {
            bawaan()
        } else {
            SubcomposeAsyncImage(
                model = alamatFoto(url),
                contentDescription = "Foto $nama",
                contentScale = ContentScale.Crop,
                loading = { Box(Modifier.fillMaxSize().background(AbuLatar)) },
                error = { bawaan() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Kartu ringkas satu pangan: foto di kiri, nama dan batas ambil, label di bawahnya. */
@Composable
fun KartuPangan(
    nama: String,
    keterangan: String,
    fotoUrl: String?,
    kategori: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit = {},
) {
    Kartu(modifier, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FotoPangan(fotoUrl, kategori, Modifier.size(84.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(nama, style = Title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(keterangan, style = Caption)
                label()
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = PrimaryDark)
        }
    }
}

// ---------- Memuat, gagal, kosong ----------

@Composable
fun SedangMemuat(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Primary)
    }
}

/** Keadaan kosong atau gagal: apa yang terjadi, lalu apa yang bisa dilakukan. */
@Composable
fun PesanKosong(
    judul: String,
    penjelasan: String,
    modifier: Modifier = Modifier,
    @DrawableRes gambar: Int? = null,
    tombol: String? = null,
    onTombol: () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().clip(BentukKartu).background(LatarLembut).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (gambar != null) Image(painterResource(gambar), contentDescription = null, modifier = Modifier.height(110.dp))
        Text(judul, style = Title, textAlign = TextAlign.Center)
        Text(penjelasan, style = Body, color = Muted, textAlign = TextAlign.Center)
        if (tombol != null) {
            Spacer(Modifier.height(4.dp))
            SecondaryButton(tombol, onTombol)
        }
    }
}

/** Tampilkan [isi] kalau datanya siap; selain itu tanda memuat atau pesan gagal + tombol coba lagi. */
fun <T> LazyListScope.kalauSiap(data: Muat<T>, onCobaLagi: () -> Unit, isi: LazyListScope.(T) -> Unit) {
    when (data) {
        Muat.Memuat -> item(key = "memuat") { SedangMemuat() }
        is Muat.Gagal -> item(key = "gagal") {
            PesanKosong("Belum bisa dimuat", data.pesan, tombol = "Coba lagi", onTombol = onCobaLagi)
        }
        is Muat.Siap -> isi(data.isi)
    }
}

// ---------- Tahapan pengambilan ----------

enum class KeadaanTahap { SELESAI, SEKARANG, NANTI }

data class Tahap(val judul: String, val keterangan: String?, val keadaan: KeadaanTahap)

/** Urutan tahap pengambilan dari atas ke bawah. Tahap sekarang paling menonjol. */
@Composable
fun DaftarTahap(tahap: List<Tahap>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        tahap.forEachIndexed { i, t ->
            Row(verticalAlignment = Alignment.Top) {
                val aktif = t.keadaan != KeadaanTahap.NANTI
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            when (t.keadaan) {
                                KeadaanTahap.SELESAI -> Primary
                                KeadaanTahap.SEKARANG -> PrimaryLightHover
                                KeadaanTahap.NANTI -> Color.White
                            },
                        )
                        .border(2.dp, if (aktif) Primary else GarisIsian, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (t.keadaan == KeadaanTahap.SELESAI) {
                        Icon(Icons.Default.Check, contentDescription = "Selesai", tint = Color.White, modifier = Modifier.size(20.dp))
                    } else {
                        Text("${i + 1}", style = BodyBold, color = if (aktif) PrimaryDark else Muted)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).padding(top = 4.dp)) {
                    Text(t.judul, style = if (t.keadaan == KeadaanTahap.NANTI) Body else BodyBold, color = if (aktif) Ink else Muted)
                    if (t.keterangan != null) Text(t.keterangan, style = Caption)
                }
            }
        }
    }
}
