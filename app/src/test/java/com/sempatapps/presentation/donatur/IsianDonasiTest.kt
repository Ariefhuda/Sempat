package com.sempatapps.presentation.donatur

import com.sempatapps.data.remote.DonasiDto
import com.sempatapps.data.remote.LokasiDto
import com.sempatapps.domain.model.Kategori
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZonedDateTime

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

    @Test
    fun `bagikan lagi menyalin isian lama tanpa foto, waktu, dan syarat`() {
        val lama = donasi(jumlah = "10 porsi", catatan = "Dibuat baru saja. Ada kacangnya")
        val salinan = IsianDonasi().disalinDari(lama)

        assertEquals("10", salinan.jumlah)
        assertEquals(Satuan.PORSI, salinan.satuan)
        assertEquals("Ada kacangnya", salinan.catatan)
        assertEquals("pagar hijau", salinan.lokasi?.patokan)
        assertEquals(3500, salinan.beratGram)
        assertNull(salinan.batas)
        assertNull(salinan.foto)
        assertFalse(salinan.layak)
    }

    @Test
    fun `jumlah lama yang tidak dikenal dikosongkan supaya diisi ulang`() {
        assertEquals("", IsianDonasi().disalinDari(donasi(jumlah = "secukupnya", catatan = "")).jumlah)
    }

    @Test
    fun `jam yang sudah lewat berarti besok`() {
        val siang = ZonedDateTime.parse("2026-12-13T12:00:00+07:00")
        assertEquals(Instant.parse("2026-12-13T12:00:00Z"), batasDariJam(19, 0, siang))
        assertEquals(Instant.parse("2026-12-14T01:00:00Z"), batasDariJam(8, 0, siang))
    }

    private fun donasi(jumlah: String, catatan: String) = DonasiDto(
        id = "d1", donaturId = "u1", namaDonatur = "Warung Bu Sri", nama = "Nasi ayam", kategori = Kategori.SIAP_SAJI.nama,
        jumlah = jumlah, beratGram = 3500, catatan = catatan, fotoUrl = "/foto/a.jpg", alamatAmbil = "Jalan A, Medan",
        latitude = 3.59, longitude = 98.67, batasAmbil = "2026-12-01T05:00:00Z", status = "SELESAI",
        dibuatPada = "2026-12-01T01:00:00Z", patokan = "pagar hijau",
    )
}
