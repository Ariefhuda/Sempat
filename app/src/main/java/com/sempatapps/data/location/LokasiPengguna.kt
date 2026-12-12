package com.sempatapps.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

private val Context.lokasiDataStore by preferencesDataStore(name = "lokasi")

/**
 * Lokasi HP saat ini dan pilihan jarak pencarian.
 *
 * Posisi GPS hanya dipakai untuk mencari yang terdekat dan menggerakkan peta. Tidak disimpan di HP,
 * dan di server tidak dicatat: yang tersimpan hanya alamat yang dipilih pengguna sendiri.
 */
@Singleton
class LokasiPengguna @Inject constructor(@ApplicationContext private val context: Context) {

    private val fused = LocationServices.getFusedLocationProviderClient(context)

    /** Jarak pencarian terakhir yang dipilih, dalam km. */
    val radiusKm: Flow<Int> = context.lokasiDataStore.data.map { it[RADIUS] ?: RADIUS_AWAL }

    /** true = cari di sekitar posisi HP sekarang; false = di sekitar alamat akun. */
    val pakaiGps: Flow<Boolean> = context.lokasiDataStore.data.map { it[PAKAI_GPS] ?: true }

    suspend fun ubahRadius(km: Int) {
        context.lokasiDataStore.edit { it[RADIUS] = km }
    }

    suspend fun ubahPakaiGps(pakai: Boolean) {
        context.lokasiDataStore.edit { it[PAKAI_GPS] = pakai }
    }

    fun adaIzin(): Boolean = IZIN.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /** false = izin ada, tapi tombol Lokasi di HP sedang dimatikan. */
    fun gpsNyala(): Boolean =
        LocationManagerCompat.isLocationEnabled(context.getSystemService(Context.LOCATION_SERVICE) as LocationManager)

    /**
     * Posisi sekarang. Posisi terakhir yang masih baru langsung dipakai supaya peta cepat terbuka;
     * kalau tidak ada, HP diminta mencari (maksimal [BATAS_TUNGGU_MS]).
     */
    @SuppressLint("MissingPermission") // dicek oleh adaIzin()
    suspend fun sekarang(): Koordinat? {
        if (!adaIzin() || !gpsNyala()) return null
        return try {
            val terakhir = fused.lastLocation.tunggu()
            if (terakhir != null && System.currentTimeMillis() - terakhir.time < MASIH_BARU_MS) return terakhir.keKoordinat()
            val permintaan = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setMaxUpdateAgeMillis(MASIH_BARU_MS)
                .build()
            val baru = withTimeoutOrNull(BATAS_TUNGGU_MS) { fused.getCurrentLocation(permintaan, null).tunggu() }
            (baru ?: terakhir)?.keKoordinat()
        } catch (_: SecurityException) {
            null // izin dicabut tepat saat dipakai
        }
    }

    /** Posisi yang terus diperbarui selama layar peta terbuka. Berhenti sendiri waktu layarnya ditutup. */
    @SuppressLint("MissingPermission")
    fun ikuti(): Flow<Koordinat> = callbackFlow {
        val penerima = object : LocationCallback() {
            override fun onLocationResult(hasil: LocationResult) {
                hasil.lastLocation?.let { trySend(it.keKoordinat()) }
            }
        }
        if (adaIzin()) {
            val permintaan = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4_000)
                .setMinUpdateDistanceMeters(5f)
                .build()
            try {
                fused.requestLocationUpdates(permintaan, penerima, Looper.getMainLooper())
            } catch (_: SecurityException) {
                close()
            }
        }
        awaitClose { fused.removeLocationUpdates(penerima) }
    }

    private fun Location.keKoordinat() = Koordinat(latitude, longitude)

    private suspend fun <T> Task<T>.tunggu(): T? = suspendCancellableCoroutine { lanjut ->
        addOnCompleteListener { lanjut.resume(if (it.isSuccessful) it.result else null) }
    }

    companion object {
        val IZIN = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        val PILIHAN_RADIUS = listOf(1, 3, 5, 10)
        private const val RADIUS_AWAL = 5
        private const val MASIH_BARU_MS = 60_000L
        private const val BATAS_TUNGGU_MS = 12_000L
        private val RADIUS = intPreferencesKey("radius_km")
        private val PAKAI_GPS = booleanPreferencesKey("pakai_gps")
    }
}
