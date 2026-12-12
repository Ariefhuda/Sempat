package com.sempatapps.presentation.donatur

import com.sempatapps.data.remote.LokasiDto
import com.sempatapps.domain.model.Kategori
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class IsianDonasiTest {
    private val sekarang = Instant.parse("2026-12-13T05:00:00Z")
    private val langkah2 = IsianDonasi(
        langkah = 2,
        nama = "Nasi ayam",
        kategori = Kategori.SIAP_SAJI,
        jumlah = "10",
        dibuat = Dibuat.BARU,
        batas = sekarang.plusSeconds(7200),
        lokasi = LokasiDto(3.59, 98.67, "Jalan A, Medan"),
        masihLayak = true,
        belumKedaluwarsa = true,
        disimpanBersih = true,
    )

    @Test
    fun `langkah pertama butuh nama, jenis, dan jumlah, tetapi foto tidak wajib`() {
        assertNotNull(IsianDonasi().kurang())
        assertNull(IsianDonasi(nama = "Roti", kategori = Kategori.ROTI_KUE, jumlah = "6").kurang())
    }

    @Test
    fun `berat dihitung dari jumlah dan satuan`() {
        assertEquals(3500, IsianDonasi(jumlah = "10", satuan = Satuan.PORSI).beratGram)
        assertEquals(1500, IsianDonasi(jumlah = "1,5", satuan = Satuan.KG).beratGram)
        assertNull(IsianDonasi(jumlah = "0").beratGram)
        assertNull(IsianDonasi(jumlah = "").beratGram)
    }

    @Test
    fun `tidak bisa lanjut tanpa ketiga syarat kelayakan`() {
        assertNull(langkah2.kurang(sekarang))
        assertFalse(langkah2.copy(masihLayak = false).layak)
        assertNotNull(langkah2.copy(belumKedaluwarsa = false).kurang(sekarang))
    }

    @Test
    fun `batas ambil yang terlalu dekat ditolak`() {
        assertNotNull(langkah2.copy(batas = sekarang.plusSeconds(60)).kurang(sekarang))
    }
}
