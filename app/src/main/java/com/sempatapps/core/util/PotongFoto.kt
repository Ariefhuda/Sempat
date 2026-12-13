package com.sempatapps.core.util

/**
 * Letak foto di dalam bingkai persegi waktu foto profil diatur.
 *
 * @param lebar ukuran foto asli dalam piksel.
 * @param bingkai sisi bingkai di layar, dalam piksel layar.
 * @param zoom 1 = sisi pendek foto pas sebesar bingkai.
 * @param geserX jarak pusat foto dari pusat bingkai, dalam piksel layar.
 */
data class LetakFoto(
    val lebar: Int,
    val tinggi: Int,
    val bingkai: Float,
    val zoom: Float = 1f,
    val geserX: Float = 0f,
    val geserY: Float = 0f,
) {
    /** Piksel layar per piksel foto. */
    val skala: Float get() = bingkai / minOf(lebar, tinggi) * zoom

    fun geser(dx: Float, dy: Float) = copy(geserX = geserX + dx, geserY = geserY + dy).rapikan()

    /** Yang di tengah bingkai tetap di tengah selama dibesarkan. */
    fun kaliZoom(kali: Float): LetakFoto {
        val baru = (zoom * kali).coerceIn(1f, ZOOM_MAKS)
        val banding = baru / zoom
        return copy(zoom = baru, geserX = geserX * banding, geserY = geserY * banding).rapikan()
    }

    /** Bagian foto yang masuk bingkai: kiri, atas, dan panjang sisinya dalam piksel foto. */
    fun potongan(): Triple<Int, Int, Int> {
        val sisi = (bingkai / skala).toInt().coerceIn(1, minOf(lebar, tinggi))
        val kiri = (lebar / 2f - geserX / skala - sisi / 2f).toInt().coerceIn(0, lebar - sisi)
        val atas = (tinggi / 2f - geserY / skala - sisi / 2f).toInt().coerceIn(0, tinggi - sisi)
        return Triple(kiri, atas, sisi)
    }

    /** Foto selalu menutup bingkai, jadi tidak pernah ada tepi kosong. */
    private fun rapikan(): LetakFoto {
        val batasX = ((lebar * skala - bingkai) / 2).coerceAtLeast(0f)
        val batasY = ((tinggi * skala - bingkai) / 2).coerceAtLeast(0f)
        return copy(geserX = geserX.coerceIn(-batasX, batasX), geserY = geserY.coerceIn(-batasY, batasY))
    }

    private companion object {
        const val ZOOM_MAKS = 4f
    }
}
