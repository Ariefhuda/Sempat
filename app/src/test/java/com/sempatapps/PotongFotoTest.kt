package com.sempatapps

import com.sempatapps.core.util.LetakFoto
import org.junit.Assert.assertEquals
import org.junit.Test

class PotongFotoTest {
    private val letak = LetakFoto(lebar = 1000, tinggi = 2000, bingkai = 500f)

    @Test
    fun `tanpa digeser yang diambil bagian tengah selebar foto`() {
        assertEquals(Triple(0, 500, 1000), letak.potongan())
    }

    @Test
    fun `digeser ke bawah berarti mengambil bagian atas foto, dan berhenti di tepinya`() {
        assertEquals(Triple(0, 300, 1000), letak.geser(0f, 100f).potongan())
        assertEquals(Triple(0, 0, 1000), letak.geser(0f, 9_999f).potongan())
        assertEquals(Triple(0, 1000, 1000), letak.geser(300f, -9_999f).potongan())
    }

    @Test
    fun `dibesarkan dua kali mengambil separuhnya, dan tidak bisa lebih kecil dari bingkai`() {
        assertEquals(Triple(250, 750, 500), letak.kaliZoom(2f).potongan())
        assertEquals(1f, letak.kaliZoom(0.1f).zoom)
        assertEquals(4f, letak.kaliZoom(100f).zoom)
    }

    @Test
    fun `setelah dikecilkan lagi foto tetap menutup bingkai`() {
        val hasil = letak.kaliZoom(4f).geser(-9_999f, 0f).kaliZoom(0.25f)
        assertEquals(0f, hasil.geserX, 0.01f)
    }
}
