package com.sempatapps.presentation.umum

import com.sempatapps.core.designsystem.component.LocalRuangNavbar
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.core.view.WindowCompat
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.Heading2
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.PrimaryLightHover
import com.sempatapps.core.designsystem.SecondaryDark
import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.data.location.TitikCari
import com.sempatapps.domain.model.namaPanggilan

/** Kerangka Beranda: kepala berwarna ikut tergulir, lalu isinya. */
@Composable
fun LayarBeranda(gelap: Boolean, kepala: @Composable () -> Unit, isi: LazyListScope.() -> Unit) {
    IkonStatusTerang(gelap)
    Box(Modifier.fillMaxSize().background(Canvas)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = TEPI, end = TEPI, bottom = LocalRuangNavbar.current + 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "kepala") { Box(Modifier.penuhSelebarLayar()) { kepala() } }
            isi()
        }
        // Alas jam dan baterai, supaya isi yang tergulir tidak bertumpuk dengannya.
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(warnaKepala(gelap)))
    }
}

private fun warnaKepala(gelap: Boolean) = if (gelap) Primary else PrimaryLightHover

/** Jam dan baterai jadi putih selama layar ini tampil di atas warna gelap. */
@Composable
private fun IkonStatusTerang(gelap: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, gelap) {
        val pengatur = WindowCompat.getInsetsController(window, view)
        pengatur.isAppearanceLightStatusBars = !gelap
        onDispose { pengatur.isAppearanceLightStatusBars = true }
    }
}

private val TEPI = 20.dp

/** Abaikan jarak tepi daftar, supaya warna kepala penuh selebar layar. */
private fun Modifier.penuhSelebarLayar() = layout { ukur, batas ->
    val tambahan = (TEPI * 2).roundToPx()
    val isi = ukur.measure(batas.offset(horizontal = tambahan))
    layout(isi.width - tambahan, isi.height) { isi.place(-tambahan / 2, 0) }
}

@Composable
fun KepalaBeranda(
    /** true = hijau tua (donatur), false = hijau muda (penerima), supaya dua peran mudah dibedakan. */
    gelap: Boolean,
    nama: String,
    judul: String,
    @DrawableRes gambar: Int,
    titik: TitikCari?,
    keterangan: String,
    notifikasiBaru: Int,
    onNotifikasi: () -> Unit,
    chatBaru: Int,
    onChat: () -> Unit,
    onUbahAlamat: () -> Unit,
) {
    val teks = if (gelap) Color.White else Ink
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(warnaKepala(gelap))
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 22.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (gelap) {
                    Image(painterResource(R.drawable.logo_putih), contentDescription = null, modifier = Modifier.height(34.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("SemPat", style = Heading2.copy(fontSize = BodyBold.fontSize * 1.2f), color = Color.White)
                } else {
                    Image(painterResource(R.drawable.logo_sempat), contentDescription = "SemPat", modifier = Modifier.height(32.dp))
                }
                Spacer(Modifier.weight(1f))
                TombolKepala(Icons.AutoMirrored.Outlined.Chat, "Chat", chatBaru, onChat)
                Spacer(Modifier.width(14.dp))
                TombolKepala(Icons.Outlined.Notifications, "Notifikasi", notifikasiBaru, onNotifikasi)
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth()) {
                Image(
                    painterResource(gambar),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.align(Alignment.BottomEnd).size(width = 124.dp, height = 132.dp)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
                )
                Column(Modifier.fillMaxWidth().padding(end = 128.dp, bottom = 14.dp)) {
                    if (nama.isNotBlank()) Text("Halo, ${namaPanggilan(nama)}", style = Body, color = teks, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(judul, style = Heading2, color = teks, modifier = Modifier.semantics { heading() })
                }
            }
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Place, contentDescription = null, tint = PrimaryDark, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(titik?.nama ?: "Mencari lokasimu…", style = BodyBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(keterangan, style = Caption)
                    }
                    TautanTeks("Ubah", onUbahAlamat)
                }
            }
        }
    }
}

@Composable
private fun TombolKepala(ikon: ImageVector, nama: String, baru: Int, onClick: () -> Unit) {
    Box {
        Surface(onClick = onClick, shape = CircleShape, color = Color.White, modifier = Modifier.size(48.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    ikon,
                    contentDescription = if (baru > 0) "$nama, $baru baru" else nama,
                    tint = PrimaryDark,
                )
            }
        }
        if (baru > 0) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(24.dp).clip(CircleShape).background(SecondaryDark),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (baru > 9) "9+" else "$baru", style = BodyBold.copy(fontSize = Caption.fontSize * 0.9f), color = Color.White)
            }
        }
    }
}
