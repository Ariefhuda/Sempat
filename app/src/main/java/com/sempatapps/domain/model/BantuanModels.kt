package com.sempatapps.domain.model

enum class StatusBantuan(val label: String) {
    DISIAPKAN("Disiapkan"),
    SIAP_DIAMBIL("Siap Diambil"),
    SELESAI("Selesai")
}

data class PesanBantuan(
    val id: String,
    val teks: String,
    val dariPenerima: Boolean,
    val waktu: String
)

data class BantuanPenerima(
    val id: String,
    val namaPangan: String,
    val kategori: String,
    val jumlah: String,
    val namaDonatur: String,
    val alamatPengambilan: String,
    val jarak: String,
    val batasPengambilan: String,
    val tanggalPengajuan: String,
    val tanggalDiterima: String? = null,
    val catatanDonatur: String = "",
    val imageName: String,
    val status: StatusBantuan,
    val pesanChat: List<PesanBantuan> = emptyList()
)
