package com.sempatapps.domain.model

import com.sempatapps.core.designsystem.component.TampilanBerkelompok
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ValidasiDaftarTest {

    private val hariIni = LocalDate.of(2026, 11, 18)
    private val ktpLengkap = KtpData(
        nik = "1271010101980001",
        nama = "SITI RAHMA",
        tanggalLahir = "12-05-1998",
        kabupatenKota = "KOTA MEDAN",
    )

    @Test
    fun `nomor HP dengan awalan 0, 62, atau 8 diterima`() {
        assertTrue(noHpValid("081234567890"))
        assertTrue(noHpValid("6281234567890"))
        assertTrue(noHpValid("81234567890"))
    }

    @Test
    fun `nomor HP terlalu pendek atau bukan 08 ditolak`() {
        assertFalse(noHpValid("0812"))
        assertFalse(noHpValid("0212345678"))
        assertFalse(noHpValid(""))
    }

    @Test
    fun `KTP lengkap tidak ada kolom salah`() {
        assertEquals(emptySet<KtpField>(), kolomKtpSalah(ktpLengkap, hariIni))
    }

    @Test
    fun `NIK kurang dari 16 angka ditandai`() {
        assertEquals(setOf(KtpField.NIK), kolomKtpSalah(ktpLengkap.copy(nik = "127101"), hariIni))
    }

    @Test
    fun `tanggal lahir yang tidak ada di kalender ditandai`() {
        assertEquals(setOf(KtpField.TANGGAL_LAHIR), kolomKtpSalah(ktpLengkap.copy(tanggalLahir = "31-02-1998"), hariIni))
    }

    @Test
    fun `tanggal lahir di masa depan ditandai`() {
        assertEquals(setOf(KtpField.TANGGAL_LAHIR), kolomKtpSalah(ktpLengkap.copy(tanggalLahir = "01-01-2030"), hariIni))
    }

    @Test
    fun `tanpa KTP cukup nama saja`() {
        assertEquals(emptySet<KtpField>(), kolomKtpSalah(KtpData(nama = "Siti Rahma"), hariIni, tanpaKtp = true))
        assertEquals(setOf(KtpField.NAMA), kolomKtpSalah(KtpData(), hariIni, tanpaKtp = true))
    }

    @Test
    fun `KTP terfoto tapi kosong semua kolom ditandai`() {
        // Alamat opsional, jadi tidak ikut dianggap wajib.
        assertEquals(setOf(KtpField.NIK, KtpField.NAMA, KtpField.TANGGAL_LAHIR, KtpField.KABUPATEN_KOTA), kolomKtpSalah(KtpData(), hariIni))
    }

    @Test
    fun `nomor yang ditempel dirapikan`() {
        listOf("+62 812-3456-7890", "0812 3456 7890", "6281234567890", "81234567890").forEach {
            assertEquals("81234567890", rapikanNoHp(it))
        }
        assertEquals("", rapikanNoHp("abc"))
    }

    @Test
    fun `nomor yang belum selesai diketik tidak ditegur`() {
        assertEquals(null, pesanNoHp("812", selesai = false))
        assertEquals("Nomornya masih kurang, coba cek lagi", pesanNoHp("812", selesai = true))
        assertTrue(pesanNoHp("21", selesai = false)!!.startsWith("Nomor HP dimulai"))
        assertEquals(null, pesanNoHp("81234567890", selesai = true))
    }

    @Test
    fun `tanggal diberi garis sendiri`() {
        assertEquals("12-05-1998", rapikanTanggal("12051998"))
        assertEquals("12-05-1998", rapikanTanggal("12/05/1998"))
        assertEquals("12-0", rapikanTanggal("120"))
    }

    @Test
    fun `nama harus punya huruf`() {
        assertFalse(namaValid("123"))
        assertFalse(namaValid("-"))
        assertTrue(namaValid("Warung 88"))
    }

    @Test
    fun `kelompok angka tidak menggeser kursor`() {
        val hasil = TampilanBerkelompok(listOf(3, 7), ' ').filter(AnnotatedString("81234567890"))
        assertEquals("812 3456 7890", hasil.text.text)
        (0..11).forEach { assertEquals(it, hasil.offsetMapping.transformedToOriginal(hasil.offsetMapping.originalToTransformed(it))) }
    }
}
