package com.sempatapps.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.scale
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.SurfaceLight
import com.sempatapps.core.util.LetakFoto
import com.sempatapps.core.util.perkecilFoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Atur letak foto profil sebelum dipasang: geser dengan jari, besarkan dengan dua jari atau tombol, putar kalau miring.
 * Tombolnya sengaja ada, karena tidak semua orang tahu gerakan mencubit layar.
 *
 * @param onPakai menerima foto yang sudah dipotong persegi (JPEG); null = fotonya tidak bisa dibuka.
 */
@Composable
fun AturFotoDialog(uri: Uri, onPakai: (ByteArray?) -> Unit, onTutup: () -> Unit) {
    val context = LocalContext.current
    val lingkup = rememberCoroutineScope()
    var foto by remember { mutableStateOf<Bitmap?>(null) }
    var bingkai by remember { mutableStateOf(0) }
    var letak by remember { mutableStateOf<LetakFoto?>(null) }

    LaunchedEffect(uri) {
        val jpeg = perkecilFoto(context, uri, SISI_ATUR)
        foto = withContext(Dispatchers.Default) { jpeg?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } }
        if (foto == null) onPakai(null)
    }
    LaunchedEffect(foto, bingkai) {
        val f = foto
        if (f != null && bingkai > 0) letak = LetakFoto(f.width, f.height, bingkai.toFloat())
    }

    Dialog(onDismissRequest = onTutup, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SurfaceLight)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Atur fotomu", style = Heading3)
            Text("Geser fotonya sampai wajahmu di dalam lingkaran.", style = Body)
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .onSizeChanged { bingkai = it.width }
                    .semantics { contentDescription = "Foto yang sedang diatur" },
                contentAlignment = Alignment.Center,
            ) {
                val f = foto
                // Setelah diputar, letak lama masih memakai ukuran foto sebelum diputar; tunggu yang baru.
                val l = letak?.takeIf { f != null && it.lebar == f.width && it.tinggi == f.height }
                if (f == null || l == null) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    val gambar = remember(f) { f.asImageBitmap() }
                    Canvas(
                        Modifier.fillMaxSize().clipToBounds().pointerInput(Unit) {
                            detectTransformGestures { _, geser, zoom, _ ->
                                letak = letak?.kaliZoom(zoom)?.geser(geser.x, geser.y)
                            }
                        },
                    ) {
                        val lebar = l.lebar * l.skala
                        val tinggi = l.tinggi * l.skala
                        drawImage(
                            gambar,
                            dstOffset = IntOffset(((size.width - lebar) / 2 + l.geserX).roundToInt(), ((size.height - tinggi) / 2 + l.geserY).roundToInt()),
                            dstSize = IntSize(lebar.roundToInt(), tinggi.roundToInt()),
                            filterQuality = FilterQuality.Medium,
                        )
                        val luar = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(center, size.width))
                            addOval(Rect(Offset.Zero, size))
                        }
                        drawPath(luar, Color.Black.copy(alpha = 0.55f))
                        drawCircle(Color.White, radius = size.width / 2 - 1.5.dp.toPx(), style = Stroke(3.dp.toPx()))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Kecil", { letak = letak?.kaliZoom(1 / 1.25f) }, Modifier.weight(1f))
                SecondaryButton("Besar", { letak = letak?.kaliZoom(1.25f) }, Modifier.weight(1f))
                SecondaryButton("Putar", { foto = foto?.putarKanan() }, Modifier.weight(1f))
            }
            PrimaryButton(
                "Pakai foto ini",
                {
                    val f = foto
                    val l = letak
                    if (f != null && l != null) lingkup.launch { onPakai(withContext(Dispatchers.Default) { f.potong(l) }) }
                },
                enabled = letak != null,
            )
            TautanTeks("Tidak jadi", onTutup)
        }
    }
}

private fun Bitmap.putarKanan(): Bitmap = Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postRotate(90f) }, true)

private fun Bitmap.potong(letak: LetakFoto): ByteArray {
    val (kiri, atas, sisi) = letak.potongan()
    val persegi = Bitmap.createBitmap(this, kiri, atas, sisi, sisi)
    val hasil = if (sisi > SISI_HASIL) persegi.scale(SISI_HASIL, SISI_HASIL) else persegi
    return ByteArrayOutputStream().use {
        hasil.compress(Bitmap.CompressFormat.JPEG, 88, it)
        it.toByteArray()
    }
}

/** Cukup besar supaya tetap tajam setelah dibesarkan, cukup kecil untuk HP murah. */
private const val SISI_ATUR = 1600
private const val SISI_HASIL = 640
