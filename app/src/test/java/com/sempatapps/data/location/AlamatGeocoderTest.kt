package com.sempatapps.data.location

import org.junit.Assert.assertEquals
import org.junit.Test

class AlamatGeocoderTest {
    @Test
    fun `alamat disusun dari jalan ke wilayah`() {
        val hasil = AlamatGeocoder.HasilBalik(
            name = "Universitas Sumatera Utara",
            address = mapOf("road" to "Jalan Tri Dharma", "house_number" to "9", "suburb" to "Padang Bulan", "city_district" to "Medan Baru", "city" to "Kota Medan"),
        )
        assertEquals(AlamatTitik("Jalan Tri Dharma No. 9, Padang Bulan, Medan Baru, Kota Medan", "Kota Medan"), AlamatGeocoder.susunAlamat(hasil))
    }

    @Test
    fun `tanpa nama jalan, wilayahnya tetap ditulis setelah bagian pertama`() {
        // Server membuang bagian pertama sebelum menampilkan lokasi ke orang lain, jadi bagian pertama tidak boleh wilayah.
        val hasil = AlamatGeocoder.HasilBalik(address = mapOf("suburb" to "Silalas", "city_district" to "Medan Barat", "city" to "Kota Medan"))
        assertEquals("Titik di peta, Silalas, Medan Barat, Kota Medan", AlamatGeocoder.susunAlamat(hasil)?.teks)
    }

    @Test
    fun `nama tempat tidak memuat jalan`() {
        assertEquals("Padang Bulan, Medan Baru", wilayahSaja("Jalan X No. 5, Padang Bulan, Medan Baru, Kota Medan"))
    }

    @Test
    fun `jarak dua titik di Medan`() {
        val jarak = jarakMeter(Koordinat(3.5896, 98.6738), Koordinat(3.5986, 98.6738))
        assertEquals(1000.0, jarak, 5.0)
    }
}
