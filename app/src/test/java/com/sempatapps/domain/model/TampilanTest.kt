package com.sempatapps.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class TampilanTest {
    private val medan = ZoneId.of("Asia/Jakarta")
    private val sekarang = Instant.parse("2026-12-13T05:00:00Z") // 12.00 WIB

    @Test
    fun `waktu ditulis relatif terhadap hari ini`() {
        assertEquals("hari ini 19.00", tulisWaktu(Instant.parse("2026-12-13T12:00:00Z"), sekarang, medan))
        assertEquals("besok 08.00", tulisWaktu(Instant.parse("2026-12-14T01:00:00Z"), sekarang, medan))
        assertEquals("kemarin 17.10", tulisWaktu(Instant.parse("2026-12-12T10:10:00Z"), sekarang, medan))
    }

    @Test
    fun `jarak dekat dalam meter, jauh dalam km`() {
        assertEquals("50 m", tulisJarak(0.01))
        assertEquals("800 m", tulisJarak(0.8))
        assertEquals("1 km", tulisJarak(0.99))
        assertEquals("1,5 km", tulisJarak(1.52))
        assertEquals("2 km", tulisJarak(2.0))
        assertEquals("12 km", tulisJarak(12.3))
    }

    @Test
    fun `berat memakai gram lalu kg`() {
        assertEquals("750 gram", tulisBerat(750))
        assertEquals("3,5 kg", tulisBerat(3500))
        assertEquals("2 kg", tulisBerat(2000))
    }

    @Test
    fun `sisa waktu hanya muncul kalau mendesak`() {
        assertNull(sisaWaktuMendesak("2026-12-13T09:00:00Z", sekarang))
        assertEquals("45 menit lagi", sisaWaktuMendesak("2026-12-13T05:45:00Z", sekarang))
        assertEquals("Waktunya habis", sisaWaktuMendesak("2026-12-13T04:59:00Z", sekarang))
    }

    @Test
    fun `inisial dan nomor HP`() {
        assertEquals("SA", inisial("Siti Aminah"))
        assertEquals("P", inisial("Pak"))
        assertEquals("?", inisial("  "))
        assertEquals("0812-3456-7890", formatNoHp("6281234567890"))
    }

    @Test
    fun `nama usaha pendek disapa utuh, nama KTP dirapikan`() {
        assertEquals("Dapur Bu Ratna", namaPanggilan("Dapur Bu Ratna"))
        assertEquals("Muhammad Arief", namaPanggilan("MUHAMMAD ARIEF HUDA"))
    }

    @Test
    fun `pilihan waktu ambil tidak menawarkan yang sudah lewat atau setelah batas`() {
        // Tengah hari, batas jam 17.00: pagi sudah lewat, malam setelah batas.
        assertEquals(listOf("Secepatnya", "Siang ini", "Sore ini"), pilihanKapan(Instant.parse("2026-12-13T10:00:00Z"), sekarang, medan))
        // Jam 20.00, batas besok jam 10.00.
        val malam = Instant.parse("2026-12-13T13:00:00Z")
        assertEquals(listOf("Secepatnya", "Malam ini", "Besok pagi"), pilihanKapan(Instant.parse("2026-12-14T03:00:00Z"), malam, medan))
        // Batasnya sebentar lagi atau sudah lewat: tetap ada satu pilihan.
        assertEquals("Secepatnya", pilihanKapan(sekarang, sekarang, medan).first())
    }
}
