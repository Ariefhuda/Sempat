package com.sempatapps.presentation.auth.register

import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import android.util.Size as UkuranKamera
import android.widget.Toast
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sempatapps.ai.ktp.DetectedBox
import com.sempatapps.ai.ktp.KotakLayar
import com.sempatapps.ai.ktp.LEBAR_BINGKAI
import com.sempatapps.ai.ktp.RASIO_KTP
import com.sempatapps.ai.ktp.bingkaiDiGambar
import com.sempatapps.ai.ktp.keLayar
import com.sempatapps.ai.ktp.ktpTerlihat
import com.sempatapps.core.designsystem.Primary
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Kamera foto KTP dengan bingkai bantuan.
 *
 * Tiap preview dipotong sesuai bingkai lalu diperiksa [deteksi] (model KTP, tanpa OCR).
 * Kolom yang terdeteksi digambar langsung di atas preview dan ikut bergerak dengan KTP,
 * ditambah garis sudut di sekeliling semua kolom (perkiraan letak kartu).
 * Bingkai jadi hijau kalau KTP terlihat, jadi pengguna tahu kapan posisinya sudah pas.
 * Tombol potret tetap bisa ditekan kapan saja; foto disimpan ke [buatUri] lalu diteruskan ke [onFoto].
 */
@Composable
fun KameraKtp(
    deteksi: (Bitmap) -> List<DetectedBox>,
    buatUri: () -> Uri,
    onFoto: (Uri) -> Unit,
    onTutup: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val deteksiTerbaru by rememberUpdatedState(deteksi)

    var kotak by remember { mutableStateOf(emptyList<KotakLayar>()) }
    val terdeteksi = ktpTerlihat(kotak.mapTo(mutableSetOf()) { it.label })
    // Kotak yang sesaat hilang (satu-dua frame) tetap ditahan supaya tidak berkedip.
    val terakhirTerlihat = remember { HashMap<String, Pair<KotakLayar, Long>>() }
    var memotret by remember { mutableStateOf(false) }
    var senterNyala by remember { mutableStateOf(false) }
    // Dibaca dari thread analisis, jadi disimpan di AtomicReference, bukan state Compose.
    val ukuranLayar = remember { AtomicReference(IntSize.Zero) }
    val analisisExecutor = remember { Executors.newSingleThreadExecutor() }

    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
            imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
            imageAnalysisOutputImageFormat = ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888
            // Bawaan analisis cuma 640x480: potongan bingkai jadi ~290 px, tulisan KTP tak terbaca model.
            imageAnalysisResolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(
                    ResolutionStrategy(
                        UkuranKamera(1920, 1440),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                    ),
                )
                .build()
        }
    }

    DisposableEffect(lifecycleOwner) {
        controller.setImageAnalysisAnalyzer(analisisExecutor) { proxy ->
            try {
                val layar = ukuranLayar.get()
                if (layar.width > 0 && layar.height > 0) {
                    val sekarang = System.currentTimeMillis()
                    periksaBingkai(proxy, layar, deteksiTerbaru).forEach { terakhirTerlihat[it.label] = it to sekarang }
                    terakhirTerlihat.values.removeAll { sekarang - it.second > TAHAN_KOTAK_MS }
                    kotak = terakhirTerlihat.values.map { it.first }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Analisis bingkai gagal", e)
            } finally {
                proxy.close()
            }
        }
        controller.bindToLifecycle(lifecycleOwner)
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            analisisExecutor.shutdown()
        }
    }

    val warnaBingkai by animateColorAsState(if (terdeteksi) Primary else Color.White, label = "warnaBingkai")

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { ukuranLayar.set(it) },
    ) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    this.controller = controller
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Posisi tiap kotak dianimasikan supaya gerakannya halus di antara frame deteksi.
        val kotakAnimasi = kotak.sortedBy { it.label }.map { k ->
            key(k.label) { k.label to animasiKotak(Rect(k.kiri, k.atas, k.kanan, k.bawah)) }
        }
        val pengukurTeks = rememberTextMeasurer()

        // Gelapkan semua kecuali bingkai KTP, lalu gambar garis bingkainya.
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            val lebar = size.width * LEBAR_BINGKAI
            val tinggi = lebar / RASIO_KTP
            val kiriAtas = Offset((size.width - lebar) / 2f, (size.height - tinggi) / 2f)
            val sudut = CornerRadius(16.dp.toPx())
            drawRect(Color.Black.copy(alpha = 0.55f))
            drawRoundRect(Color.Transparent, kiriAtas, Size(lebar, tinggi), sudut, blendMode = BlendMode.Clear)
            drawRoundRect(warnaBingkai, kiriAtas, Size(lebar, tinggi), sudut, style = Stroke(3.dp.toPx()))

            val kotakSekarang = kotakAnimasi.map { (label, rect) -> label to rect.value }
            kotakSekarang.forEach { (label, rect) -> gambarKolom(label, rect, pengukurTeks) }
            if (kotakSekarang.size >= 2) gambarSudutKartu(kotakSekarang.map { it.second }, warnaBingkai)
        }

        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onTutup) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Text("Foto KTP", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            // Senter membantu kalau ruangan gelap; tulisan KTP jadi lebih terbaca model.
            IconButton(
                onClick = {
                    senterNyala = !senterNyala
                    controller.enableTorch(senterNyala)
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (senterNyala) Color.White.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.35f)),
            ) {
                Icon(
                    if (senterNyala) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = if (senterNyala) "Matikan senter" else "Nyalakan senter",
                    tint = if (senterNyala) Color.Black else Color.White,
                )
            }
            Spacer(Modifier.width(4.dp))
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 32.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = if (terdeteksi) "KTP terdeteksi. Tahan, lalu ambil foto." else "Arahkan KTP ke dalam bingkai",
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (terdeteksi) Primary else Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(76.dp)
                    .border(4.dp, warnaBingkai, CircleShape)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(enabled = !memotret, role = Role.Button, onClickLabel = "Ambil foto") {
                        memotret = true
                        potret(
                            controller = controller,
                            context = context,
                            uri = buatUri(),
                            onBerhasil = onFoto,
                            onGagal = {
                                memotret = false
                                Toast.makeText(context, "Foto gagal diambil, coba lagi", Toast.LENGTH_SHORT).show()
                            },
                        )
                    },
            ) {
                if (memotret) CircularProgressIndicator(color = Primary, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun animasiKotak(target: Rect): State<Rect> =
    animateValueAsState(
        targetValue = target,
        typeConverter = Rect.VectorConverter,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "kotakKolom",
    )

/** Satu kolom KTP: kotak tipis transparan + nama kolomnya, seperti tampilan CV. */
private fun DrawScope.gambarKolom(label: String, rect: Rect, pengukur: TextMeasurer) {
    drawRect(Primary.copy(alpha = 0.18f), rect.topLeft, rect.size)
    drawRect(Primary, rect.topLeft, rect.size, style = Stroke(1.5.dp.toPx()))
    val teks = pengukur.measure(label, TextStyle(color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Medium))
    val pad = 3.dp.toPx()
    val atasLabel = (rect.top - teks.size.height - pad).coerceAtLeast(0f)
    drawRect(Primary, Offset(rect.left, atasLabel), Size(teks.size.width + pad * 2, teks.size.height + pad))
    drawText(teks, topLeft = Offset(rect.left + pad, atasLabel + pad / 2))
}

/** Garis sudut (gaya pemindai dokumen) di sekeliling semua kolom yang terdeteksi. */
private fun DrawScope.gambarSudutKartu(kolom: List<Rect>, warna: Color) {
    val jarak = 10.dp.toPx()
    val kiri = kolom.minOf { it.left } - jarak
    val atas = kolom.minOf { it.top } - jarak
    val kanan = kolom.maxOf { it.right } + jarak
    val bawah = kolom.maxOf { it.bottom } + jarak
    val panjang = minOf(24.dp.toPx(), (kanan - kiri) / 3f, (bawah - atas) / 3f)
    val tebal = 4.dp.toPx()
    listOf(
        Triple(Offset(kiri, atas), 1f, 1f),
        Triple(Offset(kanan, atas), -1f, 1f),
        Triple(Offset(kiri, bawah), 1f, -1f),
        Triple(Offset(kanan, bawah), -1f, -1f),
    ).forEach { (titik, arahX, arahY) ->
        drawLine(warna, titik, titik + Offset(panjang * arahX, 0f), tebal, StrokeCap.Round)
        drawLine(warna, titik, titik + Offset(0f, panjang * arahY), tebal, StrokeCap.Round)
    }
}

/** Potong preview sesuai bingkai di layar, lalu cari kolom KTP di situ; hasilnya dalam koordinat layar. */
private fun periksaBingkai(proxy: ImageProxy, layar: IntSize, deteksi: (Bitmap) -> List<DetectedBox>): List<KotakLayar> {
    val mentah = proxy.toBitmap()
    val rotasi = proxy.imageInfo.rotationDegrees
    val tegak = if (rotasi == 0) {
        mentah
    } else {
        Bitmap.createBitmap(mentah, 0, 0, mentah.width, mentah.height, Matrix().apply { postRotate(rotasi.toFloat()) }, true)
    }
    val p = bingkaiDiGambar(layar.width, layar.height, tegak.width, tegak.height)
    val potong = Bitmap.createBitmap(tegak, p.kiri, p.atas, p.lebar, p.tinggi)
    return try {
        deteksi(potong).map { keLayar(it, p, layar.width, layar.height, tegak.width, tegak.height) }
    } finally {
        if (potong !== tegak) potong.recycle()
        if (tegak !== mentah) tegak.recycle()
        mentah.recycle()
    }
}

private fun potret(
    controller: LifecycleCameraController,
    context: android.content.Context,
    uri: Uri,
    onBerhasil: (Uri) -> Unit,
    onGagal: () -> Unit,
) {
    val keluaran = context.contentResolver.openOutputStream(uri) ?: return onGagal()
    controller.takePicture(
        ImageCapture.OutputFileOptions.Builder(keluaran).build(),
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                keluaran.close()
                onBerhasil(uri)
            }

            override fun onError(exception: ImageCaptureException) {
                keluaran.close()
                Log.w(TAG, "Potret gagal", exception)
                onGagal()
            }
        },
    )
}

private const val TAG = "KameraKtp"

/** Berapa lama kotak yang tidak terdeteksi lagi tetap ditampilkan. */
private const val TAHAN_KOTAK_MS = 400L
