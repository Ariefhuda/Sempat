package com.sempatapps.presentation.auth.login

import com.sempatapps.data.remote.ApiException
import com.sempatapps.data.repository.AuthRepository
import com.sempatapps.data.repository.OtpTerkirim
import com.sempatapps.domain.model.DataDaftar
import com.sempatapps.domain.model.HomeRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private class FakeAuth(private var terakhir: String = "", private val hasil: () -> HomeRole) : AuthRepository {
        val panggilan = mutableListOf<Pair<String, String>>()
        override suspend fun masuk(noHp: String, password: String): HomeRole {
            panggilan += noHp to password
            return hasil()
        }
        override suspend fun noHpTerakhir() = terakhir
        override suspend fun ingatNoHp(noHp: String) {
            terakhir = noHp
        }
        override suspend fun kirimOtp(noHp: String) = OtpTerkirim(60, null)
        override suspend fun cekOtp(noHp: String, kode: String) = ""
        override suspend fun daftar(tokenVerifikasi: String, data: DataDaftar, password: String) = Unit

        val kodeMasuk = mutableListOf<Pair<String, String>>()
        override suspend fun kirimOtpMasuk(noHp: String) = OtpTerkirim(60, "123456")
        override suspend fun masukPakaiOtp(noHp: String, kode: String): HomeRole {
            kodeMasuk += noHp to kode
            return hasil()
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `isian salah tidak dikirim ke server dan kolomnya ditandai`() {
        val auth = FakeAuth { HomeRole.DONOR }
        val vm = LoginViewModel(auth)
        vm.ubahNoHp("123")

        vm.masuk()

        assertTrue(auth.panggilan.isEmpty())
        assertTrue(vm.state.value.cekIsian)
        assertTrue(vm.state.value.passwordKosong)
    }

    @Test
    fun `berhasil masuk menyimpan peran untuk pop-up`() {
        val auth = FakeAuth { HomeRole.RECIPIENT }
        val vm = LoginViewModel(auth)
        vm.ubahNoHp("812-3456-7890")
        vm.ubahPassword("rahasia123")

        vm.masuk()

        assertEquals(listOf("81234567890" to "rahasia123"), auth.panggilan)
        assertEquals(HomeRole.RECIPIENT, vm.state.value.berhasilSebagai)
        assertNull(vm.state.value.pesanError)
    }

    @Test
    fun `pesan error dari server ditampilkan`() {
        val vm = LoginViewModel(FakeAuth { throw ApiException("Nomor HP atau password salah") })
        vm.ubahNoHp("81234567890")
        vm.ubahPassword("salah")

        vm.masuk()

        assertEquals("Nomor HP atau password salah", vm.state.value.pesanError)
        assertNull(vm.state.value.berhasilSebagai)
        assertEquals(false, vm.state.value.sedangProses)
    }

    @Test
    fun `masuk pakai kode OTP tidak butuh password`() {
        val auth = FakeAuth { HomeRole.DONOR }
        val vm = LoginViewModel(auth)
        vm.ubahNoHp("81234567890")

        vm.mintaKode()
        vm.masukPakaiKode()

        assertTrue(auth.panggilan.isEmpty())
        assertEquals(listOf("81234567890" to "123456"), auth.kodeMasuk)
        assertEquals(HomeRole.DONOR, vm.state.value.berhasilSebagai)
    }

    @Test
    fun `nomor HP salah tidak minta kode OTP`() {
        val vm = LoginViewModel(FakeAuth { HomeRole.DONOR })
        vm.ubahNoHp("123")

        vm.mintaKode()

        assertTrue(vm.state.value.cekIsian)
        assertEquals(false, vm.state.value.isiKode)
        assertEquals(false, vm.state.value.passwordKosong)
    }

    @Test
    fun `nomor terakhir langsung terisi`() {
        val vm = LoginViewModel(FakeAuth(terakhir = "81234567890") { HomeRole.DONOR })

        assertEquals("81234567890", vm.state.value.noHp)
    }
}
