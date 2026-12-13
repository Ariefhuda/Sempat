package com.sempatapps.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Kerangka = bayangan bentuk isi layar selagi datanya dimuat. Orang langsung tahu apa yang akan muncul
 * dan di mana letaknya, dan layar tidak melompat waktu isinya datang.
 */

private val WarnaDasar = Color(0xFFDDEBE8)
private val WarnaKilau = Color(0xFFF3FAF8)

/** Warna dasar dengan kilau yang bergerak dari kiri ke kanan. */
fun Modifier.kilau(): Modifier = composed {
    val jalan by rememberInfiniteTransition(label = "kilau").animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart),
        label = "kilau",
    )
    // `jalan` dibaca di tahap gambar saja, jadi animasinya tidak menyusun ulang layar.
    drawBehind {
        val awal = size.width * jalan
        drawRect(
            Brush.linearGradient(
                listOf(WarnaDasar, WarnaKilau, WarnaDasar),
                start = Offset(awal, 0f),
                end = Offset(awal + size.width, size.height * 0.4f),
            ),
        )
    }
}

@Composable
private fun Balok(modifier: Modifier, bentuk: Shape = RoundedCornerShape(8.dp)) {
    Box(modifier.clip(bentuk).kilau())
}

/** Satu baris tulisan. [bagian] = panjangnya dibanding lebar yang tersedia. */
@Composable
private fun Baris(bagian: Float, tinggi: Dp = 16.dp) = Balok(Modifier.fillMaxWidth(bagian).height(tinggi))

/** Pembaca layar cukup menyebut "Sedang memuat", bukan tiap balok. */
private fun Modifier.sedangMemuat() = clearAndSetSemantics { contentDescription = "Sedang memuat" }

@Composable
private fun KerangkaKartuPangan() {
    Kartu {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Balok(Modifier.size(84.dp), RoundedCornerShape(14.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Baris(0.75f, 20.dp)
                Baris(0.95f)
                Balok(Modifier.width(96.dp).height(26.dp), CircleShape)
            }
        }
    }
}

@Composable
private fun KerangkaOrang() {
    Kartu {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Balok(Modifier.size(52.dp), CircleShape)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Baris(0.6f, 20.dp)
                Baris(0.9f)
            }
            Spacer(Modifier.width(14.dp))
            Balok(Modifier.width(62.dp).height(28.dp), CircleShape)
        }
    }
}

/** Daftar kartu pangan. [judul] = ada judul bagian di atasnya, seperti di Beranda. */
fun LazyListScope.kerangkaPangan(jumlah: Int = 3, judul: Boolean = false) {
    item(key = "kerangka-pangan") {
        Column(Modifier.sedangMemuat(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (judul) Baris(0.5f, 24.dp)
            repeat(jumlah) { KerangkaKartuPangan() }
        }
    }
}

/** Daftar orang: Sekitar dan daftar chat. */
fun LazyListScope.kerangkaOrang(jumlah: Int = 3, judul: Boolean = false) {
    item(key = "kerangka-orang") {
        Column(Modifier.sedangMemuat(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (judul) Baris(0.5f, 24.dp)
            repeat(jumlah) { KerangkaOrang() }
        }
    }
}

/** Beranda donatur: donasi berjalan, lalu orang yang butuh. */
fun LazyListScope.kerangkaBerandaDonatur() {
    kerangkaPangan(jumlah = 2, judul = true)
    kerangkaOrang(jumlah = 2, judul = true)
}

/** Detail pangan: foto besar, nama, keterangan, lalu orangnya. */
fun LazyListScope.kerangkaDetail() {
    item(key = "kerangka-detail") {
        Column(Modifier.sedangMemuat(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Balok(Modifier.fillMaxWidth().height(160.dp), RoundedCornerShape(14.dp))
            Baris(0.6f, 24.dp)
            Balok(Modifier.width(120.dp).height(28.dp), CircleShape)
            Kartu {
                Baris(0.8f, 18.dp)
                Baris(0.5f)
                Spacer(Modifier.height(4.dp))
                Baris(0.9f, 18.dp)
                Baris(0.65f)
            }
            KerangkaOrang()
        }
    }
}

/** Pengambilan: kartu keadaan, empat tahap, lalu tempat ambil. */
fun LazyListScope.kerangkaTahapan() {
    item(key = "kerangka-tahapan") {
        Column(Modifier.sedangMemuat(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Balok(Modifier.fillMaxWidth().height(150.dp), RoundedCornerShape(20.dp))
            Kartu {
                Baris(0.35f, 22.dp)
                listOf(0.6f, 0.7f, 0.85f, 0.55f).forEach { panjang ->
                    Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                        Balok(Modifier.size(32.dp), CircleShape)
                        Spacer(Modifier.width(14.dp))
                        Baris(panjang, 18.dp)
                    }
                }
            }
            Kartu {
                Baris(0.4f, 22.dp)
                Balok(Modifier.fillMaxWidth().height(160.dp), RoundedCornerShape(16.dp))
            }
        }
    }
}

fun LazyListScope.kerangkaNotifikasi() {
    item(key = "kerangka-notifikasi") {
        Column(Modifier.sedangMemuat(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Baris(0.3f, 22.dp)
            repeat(4) {
                Kartu {
                    Row {
                        Balok(Modifier.size(28.dp), CircleShape)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Baris(0.65f, 18.dp)
                            Baris(0.95f)
                            Baris(0.3f, 14.dp)
                        }
                    }
                }
            }
        }
    }
}

/** Gelembung percakapan kiri dan kanan bergantian. */
fun LazyListScope.kerangkaChat() {
    item(key = "kerangka-chat") {
        Column(Modifier.fillMaxWidth().sedangMemuat(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(200.dp to false, 150.dp to true, 240.dp to false, 190.dp to true).forEach { (lebar, dariSaya) ->
                Balok(
                    Modifier.align(if (dariSaya) Alignment.End else Alignment.Start).width(lebar).height(58.dp),
                    RoundedCornerShape(20.dp),
                )
            }
        }
    }
}

/** Kepala chat selagi nama lawan bicara belum diketahui. */
@Composable
fun KerangkaKepalaChat(modifier: Modifier = Modifier) {
    Row(modifier.sedangMemuat(), verticalAlignment = Alignment.CenterVertically) {
        Balok(Modifier.size(46.dp), CircleShape)
        Spacer(Modifier.width(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Balok(Modifier.width(140.dp).height(18.dp))
            Balok(Modifier.width(100.dp).height(14.dp))
        }
    }
}
