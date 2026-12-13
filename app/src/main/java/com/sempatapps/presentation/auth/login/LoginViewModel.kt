package com.sempatapps.presentation.auth.login

import com.sempatapps.domain.model.rapikanNoHp
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sempatapps.data.remote.ApiException
import com.sempatapps.data.repository.AuthRepository
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.domain.model.noHpValid
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginState(
    val noHp: String = "",
    val password: String = "",
    /** true setelah tombol Masuk ditekan sekali: baru setelah itu kolom yang salah ditandai merah. */
    val cekIsian: Boolean = false,
    /** Password cuma dicek kalau masuk pakai password, bukan pakai kode OTP. */
    val cekPassword: Boolean = false,
    /** true = sedang di layar isi kode OTP (masuk tanpa password). */
    val isiKode: Boolean = false,
    val kode: String = "",
    val kodeTerisiOtomatis: Boolean = false,
    /** Waktu (SystemClock.elapsedRealtime) kapan tombol "Kirim Ulang" boleh dipakai lagi. */
    val bisaKirimUlangPada: Long = 0L,
    val sedangProses: Boolean = false,
    val pesanError: String? = null,
    /** Terisi setelah berhasil masuk: tampilkan pop-up, lalu ke beranda sesuai peran ini. */
    val berhasilSebagai: HomeRole? = null,
) {
    val passwordKosong get() = cekPassword && password.isEmpty()
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginState())
    val state = _state.asStateFlow()

    init {
        // Nomor terakhir di HP ini langsung terisi; orangnya tinggal mengetik password.
        viewModelScope.launch {
            val terakhir = rapikanNoHp(authRepository.noHpTerakhir())
            _state.update { if (it.noHp.isEmpty()) it.copy(noHp = terakhir) else it }
        }
    }

    fun ubahNoHp(noHp: String) = _state.update { it.copy(noHp = rapikanNoHp(noHp), pesanError = null) }

    fun ubahPassword(password: String) = _state.update { it.copy(password = password, pesanError = null) }

    fun masuk() {
        val s = _state.value
        _state.update { it.copy(cekIsian = true, cekPassword = true) }
        if (!noHpValid(s.noHp) || s.password.isEmpty()) return
        proses {
            val peran = authRepository.masuk(s.noHp, s.password)
            _state.update { it.copy(berhasilSebagai = peran) }
        }
    }

    // ---- Masuk pakai kode OTP ----

    /** Tombol "Masuk pakai kode OTP": cukup nomor HP, password tidak perlu diisi. */
    fun mintaKode() {
        _state.update { it.copy(cekIsian = true, cekPassword = false) }
        if (!noHpValid(_state.value.noHp)) return
        proses {
            kirimKode()
            _state.update { it.copy(isiKode = true) }
        }
    }

    fun kirimUlangKode(onTerkirim: () -> Unit) = proses {
        kirimKode()
        onTerkirim()
    }

    fun ubahKode(kode: String) = _state.update { it.copy(kode = kode.filter(Char::isDigit).take(6), kodeTerisiOtomatis = false, pesanError = null) }

    fun masukPakaiKode() = proses {
        val peran = authRepository.masukPakaiOtp(_state.value.noHp, _state.value.kode)
        _state.update { it.copy(berhasilSebagai = peran) }
    }

    /** Tombol kembali di layar kode: balik ke form nomor HP + password. */
    fun tutupIsiKode() = _state.update { it.copy(isiKode = false, kode = "", pesanError = null) }

    private suspend fun kirimKode() {
        val otp = authRepository.kirimOtpMasuk(_state.value.noHp)
        _state.update {
            it.copy(
                // kodeDev cuma terisi kalau server OTP_DEV_MODE=true (lihat RegisterViewModel.kirimKode).
                kode = otp.kodeDev.orEmpty(),
                kodeTerisiOtomatis = otp.kodeDev != null,
                bisaKirimUlangPada = SystemClock.elapsedRealtime() + otp.kirimUlangDetik * 1000L,
            )
        }
    }

    /** Jalankan aksi ke server: tampilkan loading, tangkap error jadi pesan di layar. */
    private fun proses(aksi: suspend () -> Unit) {
        if (_state.value.sedangProses) return
        _state.update { it.copy(sedangProses = true, pesanError = null) }
        viewModelScope.launch {
            try {
                aksi()
            } catch (e: ApiException) {
                _state.update { it.copy(pesanError = e.message) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mis. balasan server rusak. Lebih baik tampil pesan daripada aplikasi tertutup sendiri.
                Log.w("LoginViewModel", "Gagal proses", e)
                _state.update { it.copy(pesanError = "Terjadi kesalahan. Coba lagi.") }
            } finally {
                _state.update { it.copy(sedangProses = false) }
            }
        }
    }
}
