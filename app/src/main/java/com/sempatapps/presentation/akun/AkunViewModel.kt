package com.sempatapps.presentation.akun

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sempatapps.data.local.SessionStore
import com.sempatapps.data.remote.ProfilDto
import com.sempatapps.data.remote.SempatApi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Data akun dari sesi login, dipakai bersama layar donatur dan penerima. */
@HiltViewModel
class AkunViewModel @Inject constructor(
    private val sessionStore: SessionStore,
    private val api: SempatApi,
) : ViewModel() {

    /** Nama dari sesi login; kosong kalau belum termuat. */
    private val _nama = MutableStateFlow("")
    val nama = _nama.asStateFlow()

    /** Profil lengkap dari server (nomor HP, kota, alamat). null = belum termuat / server tidak bisa dihubungi. */
    private val _profil = MutableStateFlow<ProfilDto?>(null)
    val profil = _profil.asStateFlow()

    init {
        viewModelScope.launch {
            val sesi = sessionStore.ambil() ?: return@launch
            _nama.value = sesi.nama
            _profil.value = runCatching { api.profilSaya(sesi.token) }.getOrNull()
            _profil.value?.nama?.takeIf { it.isNotBlank() }?.let { _nama.value = it }
        }
    }

    /** Hapus sesi di HP ini, lalu [selesai] dipanggil (pindah ke halaman awal). */
    fun keluar(selesai: () -> Unit) {
        viewModelScope.launch {
            sessionStore.hapus()
            selesai()
        }
    }
}

/** "081234567890" → "0812-3456-7890", supaya enak dibaca di halaman profil. */
fun formatNoHp(noHp: String): String {
    val angka = noHp.filter { it.isDigit() }.let { if (it.startsWith("62")) "0" + it.drop(2) else it }
    return angka.chunked(4).joinToString("-")
}
