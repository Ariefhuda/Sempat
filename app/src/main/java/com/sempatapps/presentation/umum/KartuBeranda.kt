package com.sempatapps.presentation.umum

import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.HangatLatar
import com.sempatapps.core.designsystem.HangatTua
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.LatarLembut
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.Kartu
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.core.designsystem.component.TautanTeks
import com.sempatapps.core.util.bukaPengaturanApp
import com.sempatapps.core.util.bukaPengaturanLokasi
import com.sempatapps.core.util.rememberMintaLokasi
import com.sempatapps.domain.model.HomeRole

/** true selama HP ini boleh menampilkan notifikasi SemPat. Dicek lagi tiap kembali dari pengaturan HP. */
@Composable
fun rememberNotifikasiNyala(): Boolean {
    val context = LocalContext.current
    var nyala by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { nyala = NotificationManagerCompat.from(context).areNotificationsEnabled() }
    return nyala
}

/** Tanpa notifikasi orang tidak tahu permintaannya sudah dijawab, jadi diingatkan di Beranda. */
@Composable
fun KartuNotifikasiMati(peran: HomeRole) {
    val context = LocalContext.current
    Kartu(warna = HangatLatar, garis = null) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.NotificationsOff, contentDescription = null, tint = HangatTua, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Notifikasi masih mati", style = Title)
                Text(
                    if (peran == HomeRole.DONOR) "Kamu tidak akan tahu kalau ada yang meminta panganmu." else "Kamu tidak akan tahu kalau permintaanmu sudah disetujui.",
                    style = Body,
                )
            }
        }
        SecondaryButton("Nyalakan notifikasi", { bukaPengaturanNotifikasi(context) })
    }
}

private fun bukaPengaturanNotifikasi(context: Context) {
    val layar = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    runCatching { context.startActivity(layar) }.onFailure { bukaPengaturanApp(context) }
}

private val CARA_DONATUR = listOf(
    "Tekan “Mulai berbagi”, lalu isi nama dan jumlah pangannya.",
    "Ada yang meminta? Pilih siapa yang kamu setujui.",
    "Orangnya datang mengambil ke tempatmu. Selesai.",
)
private val CARA_PENERIMA = listOf(
    "Pilih pangan yang dekat, lalu tekan “Minta pangan ini”.",
    "Tunggu donatur menyetujui. Nanti alamatnya muncul.",
    "Datang dan ambil pangannya. Gratis.",
)

/** Tiga langkah memakai SemPat, untuk yang belum pernah berbagi atau meminta. Hilang sendiri setelah itu. */
@Composable
fun KartuCaraPakai(peran: HomeRole, onPertanyaan: () -> Unit) {
    Kartu(warna = LatarLembut, garis = null) {
        Text("Cara pakainya", style = Title)
        (if (peran == HomeRole.DONOR) CARA_DONATUR else CARA_PENERIMA).forEachIndexed { i, teks ->
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(Primary), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", style = BodyBold, color = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Text(teks, style = Body, modifier = Modifier.weight(1f).padding(top = 4.dp))
            }
        }
        TautanTeks("Masih bingung? Baca pertanyaan umum", onPertanyaan)
    }
}

/** Pita di atas navbar selama HP tidak tersambung ke internet. */
@Composable
fun PitaTanpaInternet() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(HangatTua)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text("Tidak ada internet. Yang tampil mungkin belum yang terbaru.", style = BodyBold, color = Color.White)
    }
}

/**
 * Pilihan "cari dari mana" waktu tulisan Ubah di Beranda ditekan. Dulu langsung membuka peta alamat,
 * padahal yang dipakai mencari posisi HP, jadi alamat yang baru diganti terlihat tidak berpengaruh.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PilihanTempatCari(lokasiHpMati: () -> Boolean, onPakaiHp: () -> Unit, onPakaiAlamat: () -> Unit, onTutup: () -> Unit) {
    val context = LocalContext.current
    var ditolak by remember { mutableStateOf(false) }
    val minta = rememberMintaLokasi { boleh -> if (boleh) onPakaiHp() else ditolak = true }
    ModalBottomSheet(onDismissRequest = onTutup, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Canvas) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Cari dari mana?", style = Heading3, color = Ink)
            Text("Jarak dihitung dari tempat yang kamu pilih.", style = Body)
            SecondaryButton(
                "Tempatku sekarang",
                { if (lokasiHpMati()) bukaPengaturanLokasi(context) else minta() },
                ikon = Icons.Default.MyLocation,
            )
            if (ditolak) {
                Text("SemPat belum diizinkan melihat lokasi HP-mu.", style = Body)
                TautanTeks("Buka pengaturan izin", { bukaPengaturanApp(context) })
            }
            SecondaryButton("Alamat lain, pilih di peta", onPakaiAlamat, ikon = Icons.Outlined.Map)
        }
    }
}
