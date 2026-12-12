package com.sempatapps

import android.app.Application
import com.sempatapps.push.Notifikasi
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SempatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Kanal dibuat sejak awal supaya pengguna bisa mengaturnya di pengaturan HP.
        Notifikasi.buatKanal(this)
    }
}
