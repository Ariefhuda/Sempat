package com.sempatapps.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.sempatapps.MainActivity
import com.sempatapps.R
import com.sempatapps.data.local.SessionStore
import com.sempatapps.data.remote.SempatApi
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Menerima push dari server. Server mengirim `judul`, `pesan`, dan `tujuan` (layar yang dibuka). */
@AndroidEntryPoint
class SempatPushService : FirebaseMessagingService() {

    @Inject lateinit var pendaftar: PendaftarPush
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(pesan: RemoteMessage) {
        val judul = pesan.data["judul"] ?: return
        val tujuan = pesan.data["tujuan"]
        // Chat yang sedang dibuka tidak perlu notifikasi; pesannya sudah tampil di layar.
        if (tujuan != null && tujuan == LayarTerbuka.tujuan) return
        Notifikasi.tampilkan(this, judul, pesan.data["pesan"].orEmpty(), tujuan)
    }

    override fun onNewToken(token: String) {
        scope.launch { pendaftar.daftarkan() }
    }
}

/** Layar percakapan yang sedang tampil, mis. "chat:<id>". */
object LayarTerbuka {
    @Volatile var tujuan: String? = null
}

/** Memasang dan mencabut HP ini sebagai penerima push untuk akun yang sedang masuk. */
@Singleton
class PendaftarPush @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: SempatApi,
    private val sessions: SessionStore,
) {
    /** false kalau app di-build tanpa google-services.json. Notifikasi di dalam app tetap jalan. */
    private val tersedia get() = FirebaseApp.getApps(context).isNotEmpty()

    suspend fun daftarkan() {
        if (!tersedia) return
        val sesi = sessions.ambil() ?: return
        val token = tokenHp() ?: return
        runCatching { api.daftarkanPerangkat(sesi.token, token) }
            .onFailure { Log.w("PendaftarPush", "HP belum terdaftar untuk push", it) }
    }

    /** Dipanggil sebelum keluar akun, supaya notifikasi akun ini tidak muncul lagi di HP ini. */
    suspend fun cabut() {
        if (!tersedia) return
        val sesi = sessions.ambil() ?: return
        val token = tokenHp() ?: return
        runCatching { api.hapusPerangkat(sesi.token, token) }
    }

    private suspend fun tokenHp(): String? = suspendCancellableCoroutine { lanjut ->
        FirebaseMessaging.getInstance().token.addOnCompleteListener { lanjut.resume(if (it.isSuccessful) it.result else null) }
    }
}

object Notifikasi {
    const val EXTRA_TUJUAN = "tujuan"
    private const val KANAL = "sempat"

    fun buatKanal(context: Context) {
        val kanal = NotificationChannel(KANAL, "Permintaan, chat, dan pengambilan", NotificationManager.IMPORTANCE_HIGH)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(kanal)
    }

    fun tampilkan(context: Context, judul: String, isi: String, tujuan: String?) {
        val boleh = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!boleh) return
        buatKanal(context)
        // Satu tujuan = satu notifikasi, jadi 10 pesan chat tidak memenuhi layar kunci.
        val nomor = (tujuan ?: judul + isi).hashCode()
        val buka = PendingIntent.getActivity(
            context,
            nomor,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_TUJUAN, tujuan),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notifikasi = NotificationCompat.Builder(context, KANAL)
            .setSmallIcon(R.drawable.ic_notif_kecil)
            .setColor(0xFF0E7C66.toInt())
            .setContentTitle(judul)
            .setContentText(isi)
            .setStyle(NotificationCompat.BigTextStyle().bigText(isi))
            .setContentIntent(buka)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(nomor, notifikasi)
        } catch (_: SecurityException) {
            // Izin dicabut tepat saat ini; notifikasinya tetap ada di dalam app.
        }
    }
}
