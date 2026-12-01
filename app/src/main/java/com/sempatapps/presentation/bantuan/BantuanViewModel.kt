package com.sempatapps.presentation.bantuan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sempatapps.data.repository.BantuanRepository
import com.sempatapps.data.repository.DummyBantuanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BantuanViewModel(
    private val repository: BantuanRepository = DummyBantuanRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(BantuanUiState())
    val uiState: StateFlow<BantuanUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeDaftarBantuan().collect { daftar ->
                _uiState.update { it.copy(semuaBantuan = daftar) }
            }
        }
    }

    fun pilihTab(tab: BantuanTab) {
        _uiState.update { it.copy(tabAktif = tab) }
    }

    fun pilihKategori(kategori: String?) {
        _uiState.update { state ->
            val kategoriBaru = if (state.kategoriTerpilih == kategori) null else kategori
            state.copy(kategoriTerpilih = kategoriBaru)
        }
    }

    fun resetFilter() {
        _uiState.update { it.copy(kategoriTerpilih = null) }
    }

    fun konfirmasiDiterima(bantuanId: String) {
        repository.konfirmasiDiterima(bantuanId)
    }

    fun kirimPesan(bantuanId: String, teks: String) {
        repository.kirimPesan(bantuanId, teks)
    }

    fun ajukan(bantuan: com.sempatapps.domain.model.BantuanPenerima) {
        repository.ajukan(bantuan)
    }
}

