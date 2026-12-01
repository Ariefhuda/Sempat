package com.sempatapps.navigation

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

/**
 * Pindah tab seperti bottom bar umumnya: tiap tab ingat posisinya,
 * dan back dari tab mana pun kembali ke tab pertama (Beranda).
 * Dipakai bersama oleh DonaturApp dan PenerimaApp.
 */
internal fun NavHostController.bukaTab(rute: Any) {
    navigate(rute) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
