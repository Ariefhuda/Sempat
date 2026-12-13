package com.sempatapps.core.designsystem.component

import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.Gravity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.imageLoader
import coil.request.ImageRequest
import com.sempatapps.R
import com.sempatapps.core.designsystem.AbuLatar
import com.sempatapps.core.designsystem.InfoTua
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.SecondaryDark
import com.sempatapps.data.location.Koordinat
import com.sempatapps.data.remote.alamatFoto
import com.sempatapps.domain.model.inisial
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.light.Light
import org.maplibre.android.style.light.Position
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.sin

/** Titik awal kalau lokasi belum diketahui: pusat Kota Medan. */
val PusatMedan = Koordinat(3.5896, 98.6738)

/** Satu orang atau tempat di peta, ditandai dengan foto profilnya. */
data class PenandaPeta(
    val id: String,
    val nama: String,
    val titik: Koordinat,
    /** Alamat foto dari server; null = inisial namanya. */
    val fotoUrl: String? = null,
    val warna: WarnaPenanda = WarnaPenanda.HIJAU,
)

enum class WarnaPenanda { HIJAU, JINGGA }

/** Pengendali kamera peta: pindah ke satu titik, atau kembali mengikuti posisi pengguna. */
@Stable
class KendaliPeta {
    internal var map by mutableStateOf<MapLibreMap?>(null)

    /** Bagian bawah peta yang tertutup panel (piksel), supaya titik yang dituju tetap di tengah yang kelihatan. */
    internal var tertutupBawah = 0

    /** true setelah mesin petanya siap menerima perintah. */
    val siap get() = map != null

    /** true = kamera ikut bergerak bersama posisi HP. Berhenti begitu pengguna menggeser peta. */
    var mengikuti by mutableStateOf(true)
        private set

    fun ikuti(titik: Koordinat?, zoom: Double = ZOOM_DEKAT) {
        mengikuti = true
        if (titik != null) terbang(titik, zoom)
    }

    /** Terbang ke [titik] dengan sudut pandang miring, seperti melihat kota dari atas gedung. */
    fun ke(titik: Koordinat, zoom: Double = ZOOM_DEKAT) {
        mengikuti = false
        terbang(titik, zoom)
    }

    internal fun geser(titik: Koordinat) {
        val m = map ?: return
        val kini = m.cameraPosition
        m.animateCamera(CameraUpdateFactory.newCameraPosition(kamera(titik, kini.zoom, kini.tilt, kini.bearing, tertutupBawah)), 700)
    }

    internal fun digeserPengguna() {
        mengikuti = false
    }

    private fun terbang(titik: Koordinat, zoom: Double) {
        val m = map ?: return
        val arah = m.cameraPosition.bearing
        m.animateCamera(CameraUpdateFactory.newCameraPosition(kamera(titik, zoom, kemiringan(zoom), arah, tertutupBawah)), 1_300)
    }
}

@Composable
fun rememberKendaliPeta(): KendaliPeta = remember { KendaliPeta() }

/**
 * Peta 3D dari data OpenStreetMap: gedung berdiri sesuai tingginya dan orang tampil dengan foto profil.
 * Ubin peta dari openfreemap.org (gratis, tanpa kunci). Tulisan sumber data wajib tetap terlihat.
 *
 * @param pusat titik yang dilihat waktu peta dibuka.
 * @param lokasiSaya posisi HP sekarang, tampil sebagai titik biru. null = tidak diketahui.
 * @param radiusKm kalau diisi, lingkaran jangkauan digambar di sekeliling [pusatRadius].
 * @param onPusatBerubah titik tengah peta setiap peta berhenti bergerak (untuk memilih alamat).
 */
@Composable
fun Peta3D(
    pusat: Koordinat,
    modifier: Modifier = Modifier,
    kendali: KendaliPeta = rememberKendaliPeta(),
    zoomAwal: Double = ZOOM_DEKAT,
    penanda: List<PenandaPeta> = emptyList(),
    terpilih: String? = null,
    lokasiSaya: Koordinat? = null,
    radiusKm: Int? = null,
    pusatRadius: Koordinat = pusat,
    bisaDigeser: Boolean = true,
    ruangBawah: Dp = 0.dp,
    onPenandaKlik: (PenandaPeta) -> Unit = {},
    onPusatBerubah: (Koordinat) -> Unit = {},
) {
    val context = LocalContext.current
    val kepadatan = LocalDensity.current.density
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val penandaTerbaru by rememberUpdatedState(penanda)
    val klik by rememberUpdatedState(onPenandaKlik)
    val pusatBerubah by rememberUpdatedState(onPusatBerubah)
    var style by remember { mutableStateOf<Style?>(null) }

    val mapView = remember {
        MapLibre.getInstance(context)
        val opsi = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true) // ikut animasi pindah layar dan bisa ditaruh di dalam daftar
            .camera(kamera(pusat, zoomAwal, KEMIRINGAN, ARAH_AWAL))
            .attributionGravity(Gravity.BOTTOM or Gravity.END)
            .logoEnabled(false)
            .compassEnabled(false)
        MapView(context, opsi).apply { onCreate(null) }
    }

    DisposableEffect(lifecycle, mapView) {
        val pengamat = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(pengamat)
        onDispose {
            lifecycle.removeObserver(pengamat)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            kendali.map = null
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            map.uiSettings.apply {
                setAllGesturesEnabled(bisaDigeser)
                isAttributionEnabled = true
            }
            map.setMinZoomPreference(4.0)
            map.setMaxZoomPreference(19.0)
            map.addOnCameraMoveStartedListener { alasan ->
                if (alasan == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) kendali.digeserPengguna()
            }
            map.addOnCameraIdleListener {
                map.cameraPosition.target?.let { pusatBerubah(Koordinat(it.latitude, it.longitude)) }
            }
            map.addOnMapClickListener { titik ->
                val layar = map.projection.toScreenLocation(titik)
                val r = 14 * kepadatan
                val area = RectF(layar.x - r, layar.y - r, layar.x + r, layar.y + r)
                val id = map.queryRenderedFeatures(area, LAPIS_ORANG).firstOrNull()?.getStringProperty("id")
                val orang = penandaTerbaru.firstOrNull { it.id == id }
                if (orang != null) klik(orang)
                orang != null
            }
            map.setStyle(Style.Builder().fromUri(GAYA_PETA)) { s ->
                warnai(s)
                tambahLapisan(s)
                style = s
            }
            kendali.map = map
        }
    }

    // Tombol dan tulisan sumber peta naik kalau ada panel di bawah.
    LaunchedEffect(kendali.map, ruangBawah) {
        val bawah = (ruangBawah.value * kepadatan).toInt()
        kendali.map?.apply {
            kendali.tertutupBawah = bawah
            moveCamera(CameraUpdateFactory.paddingTo(0.0, 0.0, 0.0, bawah.toDouble()))
            uiSettings.setAttributionMargins(0, 0, (8 * kepadatan).toInt(), bawah + (8 * kepadatan).toInt())
        }
    }

    // Foto orang dimuat dulu, baru penandanya dipasang. Foto yang gagal diganti inisial.
    LaunchedEffect(style, penanda, terpilih) {
        val s = style ?: return@LaunchedEffect
        val gambar = coroutineScope {
            penanda.map { orang -> async { orang to buatPenanda(context, orang, orang.id == terpilih, kepadatan) } }.awaitAll()
        }
        if (!s.isFullyLoaded) return@LaunchedEffect
        val fitur = gambar.map { (orang, bitmap) ->
            val kunci = "orang-${orang.id}-${orang.id == terpilih}"
            s.addImage(kunci, bitmap)
            Feature.fromGeometry(Point.fromLngLat(orang.titik.longitude, orang.titik.latitude)).apply {
                addStringProperty("id", orang.id)
                addStringProperty("gambar", kunci)
                addStringProperty("nama", orang.nama)
                addNumberProperty("urut", if (orang.id == terpilih) 1 else 0)
            }
        }
        s.getSourceAs<GeoJsonSource>(SUMBER_ORANG)?.setGeoJson(FeatureCollection.fromFeatures(fitur))
    }

    LaunchedEffect(style, lokasiSaya) {
        val sumber = style?.takeIf { it.isFullyLoaded }?.getSourceAs<GeoJsonSource>(SUMBER_SAYA) ?: return@LaunchedEffect
        val isi = lokasiSaya?.let { listOf(Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude))) }.orEmpty()
        sumber.setGeoJson(FeatureCollection.fromFeatures(isi))
        if (lokasiSaya != null && kendali.mengikuti && bisaDigeser) kendali.geser(lokasiSaya)
    }

    LaunchedEffect(style, radiusKm, pusatRadius) {
        val sumber = style?.takeIf { it.isFullyLoaded }?.getSourceAs<GeoJsonSource>(SUMBER_RADIUS) ?: return@LaunchedEffect
        val isi = radiusKm?.let { listOf(Feature.fromGeometry(lingkaran(pusatRadius, it * 1000.0))) }.orEmpty()
        sumber.setGeoJson(FeatureCollection.fromFeatures(isi))
    }

    // Titik biru berdenyut pelan, supaya "kamu di sini" mudah ditemukan.
    DisposableEffect(style, lokasiSaya != null) {
        val s = style
        val animasi = if (s != null && lokasiSaya != null) {
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1_800
                repeatCount = ValueAnimator.INFINITE
                var langkah = -1
                addUpdateListener {
                    val t = it.animatedValue as Float
                    // Cukup belasan gambar per detik; menggambar ulang peta tiap frame menguras baterai.
                    val baru = (t * 24).toInt()
                    if (baru != langkah && s.isFullyLoaded) {
                        langkah = baru
                        s.getLayerAs<CircleLayer>(LAPIS_DENYUT)?.setProperties(
                            PropertyFactory.circleRadius(10f + 22f * t),
                            PropertyFactory.circleOpacity(0.35f * (1f - t)),
                        )
                    }
                }
                start()
            }
        } else {
            null
        }
        onDispose { animasi?.cancel() }
    }

    Box(modifier.background(AbuLatar)) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        // Petanya belum tergambar: tampilkan kilau, bukan kotak abu-abu kosong.
        if (style == null) Box(Modifier.fillMaxSize().kilau())
    }
}

/** Alas samar di balik jam dan baterai supaya tetap terbaca di atas peta. */
@Composable
fun AlasStatus() {
    Spacer(
        Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
            .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.78f)),
    )
}

// ---------- Kamera ----------

const val ZOOM_DEKAT = 16.2
private const val KEMIRINGAN = 60.0
private const val ZOOM_GEDUNG = 14.8f
private const val ARAH_AWAL = -18.0

/** Zoom supaya lingkaran berjari-jari [meter] pas selebar layar HP. */
fun zoomUntukJarak(meter: Double): Double =
    log2(KELILING_BUMI * LEBAR_LAYAR_DP / (UBIN_DP * 2 * meter.coerceAtLeast(1.0)))

fun zoomUntukRadius(km: Int): Double = zoomUntukJarak(km * 1_100.0)

/** Dekat = miring seperti melihat dari atas gedung. Jauh = hampir tegak lurus, supaya jangkauannya terbaca. */
private fun kemiringan(zoom: Double): Double = if (zoom >= 14.5) KEMIRINGAN else 20.0

private const val KELILING_BUMI = 40_075_016.0
private const val LEBAR_LAYAR_DP = 360.0
private const val UBIN_DP = 512.0

private fun kamera(titik: Koordinat, zoom: Double, miring: Double, arah: Double, bawah: Int = 0): CameraPosition =
    CameraPosition.Builder()
        .target(LatLng(titik.latitude, titik.longitude))
        .zoom(zoom).tilt(miring).bearing(arah)
        .padding(0.0, 0.0, 0.0, bawah.toDouble())
        .build()

private fun lingkaran(pusat: Koordinat, meter: Double): Polygon {
    val lat = meter / 111_320.0
    val lng = lat / cos(pusat.latitude * PI / 180)
    val titik = (0..72).map {
        val sudut = 2 * PI * it / 72
        Point.fromLngLat(pusat.longitude + lng * cos(sudut), pusat.latitude + lat * sin(sudut))
    }
    return Polygon.fromLngLats(listOf(titik))
}

// ---------- Gaya peta ----------

private const val GAYA_PETA = "https://tiles.openfreemap.org/styles/liberty"
private const val SUMBER_ORANG = "sempat-orang"
private const val SUMBER_SAYA = "sempat-saya"
private const val SUMBER_RADIUS = "sempat-radius"
private const val LAPIS_ORANG = "sempat-orang"
private const val LAPIS_DENYUT = "sempat-saya-denyut"

/**
 * Warna peta bergaya kota pantai sore hari: laut biru toska, taman hijau segar, jalan krem,
 * dan gedung dari krem ke merah muda makin tinggi.
 */
private fun warnai(style: Style) {
    style.layers.forEach { lapisan ->
        val id = lapisan.id
        when (lapisan) {
            is BackgroundLayer -> lapisan.setProperties(PropertyFactory.backgroundColor("#FBF1E4"))
            is FillLayer -> when {
                id == "water" -> lapisan.setProperties(PropertyFactory.fillColor("#5CCBD6"))
                id == "park" || id == "landcover_grass" || id == "landcover_wood" ->
                    lapisan.setProperties(PropertyFactory.fillColor("#A9DC9C"), PropertyFactory.fillOpacity(0.85f))
                id == "landuse_residential" -> lapisan.setProperties(PropertyFactory.fillColor("#F8E9D8"))
                id == "landuse_pitch" || id == "landuse_track" || id == "landuse_cemetery" ->
                    lapisan.setProperties(PropertyFactory.fillColor("#BFE3B0"))
                id == "landuse_school" || id == "landuse_hospital" -> lapisan.setProperties(PropertyFactory.fillColor("#FBDCCB"))
                // Dari jauh gedung cukup datar dan samar; dari dekat digantikan building-3d yang berdiri.
                id == "building" -> {
                    lapisan.minZoom = 13.5f
                    lapisan.maxZoom = ZOOM_GEDUNG
                    lapisan.setProperties(PropertyFactory.fillColor("#F6DFC8"), PropertyFactory.fillOutlineColor("#F0D2B6"))
                }
            }
            is LineLayer -> when {
                id.startsWith("waterway") -> lapisan.setProperties(PropertyFactory.lineColor("#5CCBD6"))
                "casing" in id -> lapisan.setProperties(PropertyFactory.lineColor("#E3CDB3"))
                "motorway" in id || "trunk" in id -> lapisan.setProperties(PropertyFactory.lineColor("#FFC27A"))
                "secondary" in id -> lapisan.setProperties(PropertyFactory.lineColor("#FFE0AE"))
                "minor" in id || "street" in id || "service" in id -> lapisan.setProperties(PropertyFactory.lineColor("#FFFFFF"))
            }
            is FillExtrusionLayer -> {
                lapisan.minZoom = ZOOM_GEDUNG
                lapisan.setProperties(
                    // Banyak gedung di OpenStreetMap belum diisi tingginya. Yang rendah dinaikkan sedikit
                    // supaya kota tetap terasa berdiri, bukan rata.
                    PropertyFactory.fillExtrusionHeight(
                        Expression.max(
                            Expression.literal(7),
                            Expression.product(Expression.literal(1.35), tinggiGedung()),
                        ),
                    ),
                    PropertyFactory.fillExtrusionColor(
                        Expression.interpolate(
                            Expression.linear(), tinggiGedung(),
                            Expression.stop(0, Expression.color(android.graphics.Color.parseColor("#FFE8CF"))),
                            Expression.stop(12, Expression.color(android.graphics.Color.parseColor("#FFD2B0"))),
                            Expression.stop(30, Expression.color(android.graphics.Color.parseColor("#FFB49B"))),
                            Expression.stop(70, Expression.color(android.graphics.Color.parseColor("#F49AA6"))),
                        ),
                    ),
                    PropertyFactory.fillExtrusionOpacity(1f),
                    PropertyFactory.fillExtrusionVerticalGradient(true),
                )
            }
            is SymbolLayer -> when {
                // Ikon toko kecil dan panah jalan bikin ramai; yang penting di sini orang dan pangannya.
                id == "poi_r20" || id == "poi_r7" || id.startsWith("road_one_way") ->
                    lapisan.setProperties(PropertyFactory.visibility(Property.NONE))
                id.startsWith("highway-name") || id.startsWith("label") -> lapisan.setProperties(
                    PropertyFactory.textHaloColor("#FFFFFF"),
                    PropertyFactory.textHaloWidth(1.6f),
                    PropertyFactory.textColor("#3D4645"),
                )
            }
        }
    }
    style.light?.apply {
        anchor = Property.ANCHOR_MAP
        setPosition(Position.fromPosition(1.3f, 235f, 38f)) // matahari sore dari barat daya
        setColor("#FFF1DC")
        intensity = 0.25f
    }
}

private fun tinggiGedung(): Expression =
    Expression.coalesce(Expression.get("render_height"), Expression.literal(5))

private fun tambahLapisan(style: Style) {
    style.addSource(GeoJsonSource(SUMBER_RADIUS))
    style.addSource(GeoJsonSource(SUMBER_SAYA))
    style.addSource(GeoJsonSource(SUMBER_ORANG))

    val hijau = Primary.toArgb()
    val bawahGedung = "building-3d"
    val daerah = FillLayer("sempat-radius-isi", SUMBER_RADIUS).withProperties(
        PropertyFactory.fillColor(hijau),
        PropertyFactory.fillOpacity(0.07f),
    )
    val tepi = LineLayer("sempat-radius-tepi", SUMBER_RADIUS).withProperties(
        PropertyFactory.lineColor(hijau),
        PropertyFactory.lineWidth(2.5f),
        PropertyFactory.lineDasharray(arrayOf(2f, 1.6f)),
    )
    if (style.getLayer(bawahGedung) != null) {
        style.addLayerBelow(daerah, bawahGedung)
        style.addLayerBelow(tepi, bawahGedung)
    } else {
        style.addLayer(daerah)
        style.addLayer(tepi)
    }

    val biru = InfoTua.toArgb()
    style.addLayer(
        CircleLayer(LAPIS_DENYUT, SUMBER_SAYA).withProperties(
            PropertyFactory.circleColor(biru),
            PropertyFactory.circleRadius(10f),
            PropertyFactory.circleOpacity(0.3f),
            PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP),
        ),
    )
    style.addLayer(
        CircleLayer("sempat-saya-titik", SUMBER_SAYA).withProperties(
            PropertyFactory.circleColor(biru),
            PropertyFactory.circleRadius(9f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(3.5f),
        ),
    )
    style.addLayer(
        SymbolLayer(LAPIS_ORANG, SUMBER_ORANG).withProperties(
            PropertyFactory.iconImage(Expression.get("gambar")),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            // Foto selalu tegak menghadap layar walau petanya miring, dan tidak pernah disembunyikan.
            PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.symbolSortKey(Expression.get("urut")),
            PropertyFactory.iconSize(
                Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(11, 0.72f), Expression.stop(15, 1f)),
            ),
            PropertyFactory.textField(Expression.get("nama")),
            PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
            PropertyFactory.textSize(14f),
            PropertyFactory.textColor(Ink.toArgb()),
            PropertyFactory.textHaloColor("#FFFFFF"),
            PropertyFactory.textHaloWidth(2f),
            PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
            PropertyFactory.textOffset(arrayOf(0f, 0.2f)),
            PropertyFactory.textMaxWidth(9f),
            PropertyFactory.textOptional(true),
        ),
    )
}

// ---------- Penanda foto ----------

/** Foto bulat berbingkai dengan ekor lancip di bawah, seperti pin peta. */
private suspend fun buatPenanda(context: Context, orang: PenandaPeta, terpilih: Boolean, kepadatan: Float): Bitmap {
    val foto = orang.fotoUrl?.let { url ->
        val permintaan = ImageRequest.Builder(context).data(alamatFoto(url)).size(192).allowHardware(false).build()
        context.imageLoader.execute(permintaan).drawable?.toBitmap()
    }
    val warna = (if (orang.warna == WarnaPenanda.HIJAU) Primary else SecondaryDark).toArgb()
    val diameter = (if (terpilih) 68 else 54) * kepadatan
    val bingkai = (if (terpilih) 5 else 4) * kepadatan
    val ekor = 11 * kepadatan
    val bayangan = 4 * kepadatan
    val lebar = diameter + 2 * bayangan
    val bitmap = createBitmap(lebar.toInt(), (diameter + ekor + bayangan).toInt())
    val kanvas = Canvas(bitmap)
    val x = lebar / 2
    val y = bayangan / 2 + diameter / 2
    val kuas = Paint(Paint.ANTI_ALIAS_FLAG)

    kuas.color = warna
    kuas.setShadowLayer(bayangan * 0.7f, 0f, bayangan * 0.4f, 0x55000000)
    val bentuk = Path().apply {
        addCircle(x, y, diameter / 2, Path.Direction.CW)
        moveTo(x - ekor * 0.85f, y + diameter / 2 - ekor * 0.35f)
        lineTo(x, y + diameter / 2 + ekor * 0.9f)
        lineTo(x + ekor * 0.85f, y + diameter / 2 - ekor * 0.35f)
        close()
    }
    kanvas.drawPath(bentuk, kuas)
    kuas.clearShadowLayer()
    kuas.color = android.graphics.Color.WHITE
    kanvas.drawCircle(x, y, diameter / 2 - bingkai * 0.65f, kuas)

    val jari = diameter / 2 - bingkai * 1.25f
    if (foto != null) {
        val skala = 2 * jari / minOf(foto.width, foto.height)
        kuas.shader = BitmapShader(foto, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(
                Matrix().apply {
                    setScale(skala, skala)
                    postTranslate(x - foto.width * skala / 2, y - foto.height * skala / 2)
                },
            )
        }
        kanvas.drawCircle(x, y, jari, kuas)
    } else {
        kuas.color = warnaInisial(orang.nama).toArgb()
        kanvas.drawCircle(x, y, jari, kuas)
        kuas.color = android.graphics.Color.WHITE
        kuas.textAlign = Paint.Align.CENTER
        kuas.textSize = jari * 0.85f
        kuas.typeface = ResourcesCompat.getFont(context, R.font.figtree_bold) ?: Typeface.DEFAULT_BOLD
        kanvas.drawText(inisial(orang.nama), x, y - (kuas.ascent() + kuas.descent()) / 2, kuas)
    }
    return bitmap
}

private val WARNA_INISIAL = listOf(0xFF0E7C66, 0xFF134F82, 0xFF8A3D06, 0xFF6A3D8F, 0xFF9A2F55, 0xFF3F6212)

/** Warna latar inisial. Nama yang sama selalu dapat warna yang sama. */
fun warnaInisial(nama: String): androidx.compose.ui.graphics.Color =
    androidx.compose.ui.graphics.Color(WARNA_INISIAL[abs(nama.hashCode() % WARNA_INISIAL.size)])
