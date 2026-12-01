package com.sempatapps.presentation.bantuan

import com.sempatapps.domain.model.BantuanPenerima
import com.sempatapps.domain.model.StatusBantuan

enum class BantuanTab(val label: String) {
    PROSES("Proses"),
    SELESAI("Selesai")
}

val KategoriBantuanDefault = listOf(
    "Roti & Kue",
    "Makanan Siap Saji",
    "Sayur & Buah",
    "Kebutuhan Pokok",
    "Lainnya"
)

data class BantuanUiState(
    val semuaBantuan: List<BantuanPenerima> = emptyList(),
    val tabAktif: BantuanTab = BantuanTab.PROSES,
    val kategoriTerpilih: String? = null,
    val daftarKategori: List<String> = KategoriBantuanDefault
) {
    val jumlahProses: Int
        get() = semuaBantuan.count { it.status != StatusBantuan.SELESAI }

    val jumlahSelesai: Int
        get() = semuaBantuan.count { it.status == StatusBantuan.SELESAI }

    val daftarBantuanTampil: List<BantuanPenerima>
        get() = semuaBantuan
            .filter { item ->
                when (tabAktif) {
                    BantuanTab.PROSES -> item.status != StatusBantuan.SELESAI
                    BantuanTab.SELESAI -> item.status == StatusBantuan.SELESAI
                }
            }
            .filter { item ->
                kategoriTerpilih == null || item.kategori == kategoriTerpilih
            }
}
