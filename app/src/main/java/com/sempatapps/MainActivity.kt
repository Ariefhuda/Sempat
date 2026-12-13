package com.sempatapps

import com.sempatapps.core.util.UkuranTulisan
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sempatapps.navigation.AppNavGraph
import com.sempatapps.push.Notifikasi
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Layar yang diminta notifikasi yang ditekan, mis. "chat:<id>". null = buka seperti biasa. */
    private var tujuan by mutableStateOf<String?>(null)

    override fun attachBaseContext(dasar: Context) = super.attachBaseContext(UkuranTulisan.pasang(dasar))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App selalu berwarna terang, jadi ikon jam dan baterai selalu gelap walau HP-nya mode gelap.
        val terang = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(terang, terang)
        if (savedInstanceState == null) tujuan = intent.getStringExtra(Notifikasi.EXTRA_TUJUAN)
        setContent {
            AppNavGraph(tujuan = tujuan, onTujuanDibuka = { tujuan = null })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Notifikasi.EXTRA_TUJUAN)?.let { tujuan = it }
    }
}
