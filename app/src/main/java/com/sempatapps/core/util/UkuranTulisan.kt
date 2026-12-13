package com.sempatapps.core.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.core.content.edit

/** Ukuran tulisan di seluruh aplikasi, dipilih di Profil. Dikalikan dengan ukuran tulisan di setelan HP. */
enum class UkuranTulisan(val nama: String, val kali: Float) {
    BIASA("Biasa", 1f),
    BESAR("Besar", 1.15f),
    SANGAT_BESAR("Sangat besar", 1.3f),
    ;

    companion object {
        private const val BERKAS = "tampilan"
        private const val KUNCI = "ukuran_tulisan"

        // SharedPreferences, bukan DataStore: harus terbaca sebelum layar pertama digambar.
        fun ambil(context: Context): UkuranTulisan {
            val nama = context.getSharedPreferences(BERKAS, Context.MODE_PRIVATE).getString(KUNCI, null)
            return entries.firstOrNull { it.name == nama } ?: BIASA
        }

        /** Simpan lalu gambar ulang semua layar. Layar yang sedang terbuka tetap di tempatnya. */
        fun ganti(context: Context, baru: UkuranTulisan) {
            if (baru == ambil(context)) return
            context.getSharedPreferences(BERKAS, Context.MODE_PRIVATE).edit { putString(KUNCI, baru.name) }
            var c = context
            while (c is ContextWrapper && c !is ComponentActivity) c = c.baseContext
            (c as? ComponentActivity)?.recreate()
        }

        /** Dipasang di MainActivity.attachBaseContext, jadi ikut berlaku di pop-up dan lembar bawah. */
        fun pasang(dasar: Context): Context {
            val kali = ambil(dasar).kali
            if (kali == 1f) return dasar
            // Hanya fontScale yang diisi; setelan HP lain (bahasa, layar) mengikuti aslinya.
            val ubah = Configuration().apply { fontScale = dasar.resources.configuration.fontScale * kali }
            return dasar.createConfigurationContext(ubah)
        }
    }
}
