package com.sempatapps.core.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** true selama HP tersambung ke internet. Berubah sendiri begitu sinyal hilang atau kembali. */
@Composable
fun rememberAdaInternet(): State<Boolean> {
    val context = LocalContext.current
    val manajer = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    val ada = remember { mutableStateOf(manajer.tersambung()) }
    DisposableEffect(manajer) {
        val pemantau = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, kemampuan: NetworkCapabilities) {
                ada.value = kemampuan.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }

            override fun onLost(network: Network) {
                ada.value = false
            }
        }
        manajer.registerDefaultNetworkCallback(pemantau)
        onDispose { manajer.unregisterNetworkCallback(pemantau) }
    }
    return ada
}

private fun ConnectivityManager.tersambung(): Boolean =
    getNetworkCapabilities(activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
