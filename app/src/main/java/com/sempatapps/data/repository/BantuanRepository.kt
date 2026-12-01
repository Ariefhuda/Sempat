package com.sempatapps.data.repository

import com.sempatapps.domain.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface BantuanRepository {
    fun observeDaftarBantuan(): StateFlow<List<BantuanPenerima>>
    fun konfirmasiDiterima(bantuanId: String)
    fun kirimPesan(bantuanId: String, teks: String)

    /** Pengajuan baru dari Detail Pangan → muncul paling atas di tab Bantuan. */
    fun ajukan(bantuan: BantuanPenerima)
}

class DummyBantuanRepository : BantuanRepository {
    private val daftarBantuan = MutableStateFlow(
        listOf(
            BantuanPenerima(
                id = "b1",
                namaPangan = "Roti Kaya",
                kategori = "Roti & Kue",
                jumlah = "250 g",
                namaDonatur = "Zahran Bakery",
                alamatPengambilan = "Jl. Setia Budi No. 18, Medan Sunggal, Sumatera Utara",
                jarak = "1,5 km",
                batasPengambilan = "Hari ini, 17.00 WIB",
                tanggalPengajuan = "13 Agustus 2026",
                catatanDonatur = "Silakan datang ke kasir depan dan tunjukkan halaman bantuan ini.",
                imageName = "bread_photo",
                status = StatusBantuan.SIAP_DIAMBIL,
                pesanChat = listOf(
                    PesanBantuan(
                        id = "msg_b1_1",
                        teks = "Halo, Roti Kaya sudah kami kemas dan siap diambil di Zahran Bakery ya.",
                        dariPenerima = false,
                        waktu = "13.10"
                    ),
                    PesanBantuan(
                        id = "msg_b1_2",
                        teks = "Terima kasih banyak, saya segera berangkat ke lokasi.",
                        dariPenerima = true,
                        waktu = "13.15"
                    )
                )
            ),
            BantuanPenerima(
                id = "b2",
                namaPangan = "Nasi Kotak Ayam Bakar",
                kategori = "Makanan Siap Saji",
                jumlah = "2 Porsi",
                namaDonatur = "Warung Bu Sri",
                alamatPengambilan = "Jl. Gatot Subroto No. 12, Medan",
                jarak = "2,1 km",
                batasPengambilan = "Hari ini, 18.30 WIB",
                tanggalPengajuan = "13 Agustus 2026",
                catatanDonatur = "Sedang kami kemas hangat, mohon tunggu konfirmasi siap diambil.",
                imageName = "kategori_makanan_siap_saji",
                status = StatusBantuan.DISIAPKAN,
                pesanChat = listOf(
                    PesanBantuan(
                        id = "msg_b2_1",
                        teks = "Pengajuan bantuan sudah kami terima. Makanan sedang disiapkan dulu ya.",
                        dariPenerima = false,
                        waktu = "12.40"
                    )
                )
            ),
            BantuanPenerima(
                id = "b3",
                namaPangan = "Paket Sayur Segar",
                kategori = "Sayur & Buah",
                jumlah = "500 g",
                namaDonatur = "Toko Hijau",
                alamatPengambilan = "Jl. Sunggal No. 8, Medan",
                jarak = "1,9 km",
                batasPengambilan = "Hari ini, 16.00 WIB",
                tanggalPengajuan = "13 Agustus 2026",
                catatanDonatur = "Paket sayur sudah dititipkan di meja depan toko.",
                imageName = "kategori_sayur_buah",
                status = StatusBantuan.SIAP_DIAMBIL,
                pesanChat = listOf(
                    PesanBantuan(
                        id = "msg_b3_1",
                        teks = "Paket sayur segar sudah siap diambil sebelum jam 16.00 WIB.",
                        dariPenerima = false,
                        waktu = "11.25"
                    )
                )
            ),
            BantuanPenerima(
                id = "b4",
                namaPangan = "Roti Hangat",
                kategori = "Roti & Kue",
                jumlah = "250 g",
                namaDonatur = "Zahran Bakery",
                alamatPengambilan = "Jl. Setia Budi No. 18, Medan Sunggal, Sumatera Utara",
                jarak = "1,2 km",
                batasPengambilan = "Selesai diambil",
                tanggalPengajuan = "11 Agustus 2026",
                tanggalDiterima = "11 Agustus 2026, 16.20 WIB",
                catatanDonatur = "Terima kasih sudah datang tepat waktu.",
                imageName = "bread_photo_alt",
                status = StatusBantuan.SELESAI,
                pesanChat = listOf(
                    PesanBantuan(
                        id = "msg_b4_1",
                        teks = "Roti Hangat sudah siap diambil di kasir ya.",
                        dariPenerima = false,
                        waktu = "15.45"
                    ),
                    PesanBantuan(
                        id = "msg_b4_2",
                        teks = "Sudah saya terima dengan baik, terima kasih Zahran Bakery!",
                        dariPenerima = true,
                        waktu = "16.20"
                    )
                )
            )
        )
    )

    override fun observeDaftarBantuan(): StateFlow<List<BantuanPenerima>> =
        daftarBantuan.asStateFlow()

    override fun konfirmasiDiterima(bantuanId: String) {
        daftarBantuan.update { daftar ->
            daftar.map { item ->
                if (item.id == bantuanId && item.status != StatusBantuan.SELESAI) {
                    item.copy(
                        status = StatusBantuan.SELESAI,
                        batasPengambilan = "Selesai diambil",
                        tanggalDiterima = "Hari ini"
                    )
                } else {
                    item
                }
            }
        }
    }

    override fun ajukan(bantuan: BantuanPenerima) {
        daftarBantuan.update { daftar -> listOf(bantuan) + daftar.filterNot { it.id == bantuan.id } }
    }

    override fun kirimPesan(bantuanId: String, teks: String) {
        val teksBersih = teks.trim()
        if (teksBersih.isEmpty()) return

        daftarBantuan.update { daftar ->
            daftar.map { item ->
                if (item.id == bantuanId) {
                    val pesanBaru = PesanBantuan(
                        id = "msg_${item.id}_${item.pesanChat.size + 1}",
                        teks = teksBersih,
                        dariPenerima = true,
                        waktu = "Baru saja"
                    )
                    item.copy(pesanChat = item.pesanChat + pesanBaru)
                } else {
                    item
                }
            }
        }
    }
}
