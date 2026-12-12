package com.sempatapps.core.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.sempatapps.data.location.Koordinat
import com.sempatapps.data.location.LokasiPengguna

/** Minta izin lokasi. [onHasil] dipanggil dengan true kalau izinnya ada (baru diberi atau sudah dari dulu). */
@Composable
fun rememberMintaLokasi(onHasil: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val hasil by rememberUpdatedState(onHasil)
    val peluncur = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { izin ->
        hasil(izin.values.any { it })
    }
    return remember {
        {
            val ada = LokasiPengguna.IZIN.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
            if (ada) hasil(true) else peluncur.launch(LokasiPengguna.IZIN)
        }
    }
}

/** Buka aplikasi kamera untuk memotret pangan. [onFoto] dipanggil dengan alamat fotonya. */
@Composable
fun rememberKamera(onFoto: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val selesai by rememberUpdatedState(onFoto)
    // rememberSaveable: di HP dengan memori kecil, app bisa ditutup sistem selama kamera terbuka.
    var uri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val kamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { jadi ->
        if (jadi) uri?.let(selesai)
    }
    fun buka() {
        val baru = uriFotoPangan(context)
        uri = baru
        runCatching { kamera.launch(baru) }
            .onFailure { Toast.makeText(context, "Aplikasi kamera tidak ditemukan. Pilih foto dari galeri.", Toast.LENGTH_LONG).show() }
    }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { boleh ->
        if (boleh) buka() else Toast.makeText(context, "Izin kamera belum diberikan. Kamu tetap bisa memilih foto dari galeri.", Toast.LENGTH_LONG).show()
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) buka() else izin.launch(Manifest.permission.CAMERA)
    }
}

fun bukaPengaturanLokasi(context: Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
}

fun bukaPengaturanApp(context: Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())) }
}

/** Buka layar telepon dengan nomornya sudah terisi. Pengguna sendiri yang menekan panggil. */
fun telepon(context: Context, noHp: String) {
    val angka = noHp.filter(Char::isDigit).let { if (it.startsWith("62")) "+$it" else it }
    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$angka".toUri())) }
        .onFailure { Toast.makeText(context, "Tidak ada aplikasi telepon di HP ini.", Toast.LENGTH_LONG).show() }
}

/** Buka aplikasi peta di HP (Google Maps dan sejenisnya) untuk petunjuk jalan. */
fun petunjukJalan(context: Context, tujuan: Koordinat, nama: String) {
    val titik = "${tujuan.latitude},${tujuan.longitude}"
    val geo = Intent(Intent.ACTION_VIEW, "geo:$titik?q=$titik(${Uri.encode(nama)})".toUri())
    val web = Intent(Intent.ACTION_VIEW, "https://www.google.com/maps/dir/?api=1&destination=$titik".toUri())
    runCatching { context.startActivity(geo) }
        .recoverCatching { context.startActivity(web) }
        .onFailure { Toast.makeText(context, "Tidak ada aplikasi peta di HP ini.", Toast.LENGTH_LONG).show() }
}
