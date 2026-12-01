package com.sempatapps.presentation.akun

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sempatapps.data.local.SessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Data akun dari sesi login, dipakai bersama layar donatur dan penerima. */
@HiltViewModel
class AkunViewModel @Inject constructor(
    private val sessionStore: SessionStore,
) : ViewModel() {

    /** Nama dari sesi login; kosong kalau belum termuat. */
    private val _nama = MutableStateFlow("")
    val nama = _nama.asStateFlow()

    init {
        viewModelScope.launch { _nama.value = sessionStore.ambil()?.nama.orEmpty() }
    }

    /** Hapus sesi di HP ini, lalu [selesai] dipanggil (pindah ke halaman awal). */
    fun keluar(selesai: () -> Unit) {
        viewModelScope.launch {
            sessionStore.hapus()
            selesai()
        }
    }
}
