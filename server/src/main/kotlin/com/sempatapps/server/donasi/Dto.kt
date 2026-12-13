package com.sempatapps.server.donasi

import com.sempatapps.server.auth.LokasiDto
import kotlinx.serialization.Serializable

@Serializable
data class BuatDonasiRequest(
    val nama: String,
    val kategori: String,
    /** Teks tampilan, mis. "2 bungkus". */
    val jumlah: String,
    val beratGram: Int,
    /** ISO-8601, mis. "2026-11-22T17:00:00Z" atau "2026-11-22T17:00:00+07:00". */
    val batasAmbil: String,
    val catatan: String = "",
    val fotoUrl: String? = null,
    /** Kosong = pakai lokasi di profil donatur. */
    val lokasi: LokasiDto? = null,
    /** Ditawarkan ke penerima sejauh ini: 1 sampai 10 km. */
    val radiusKm: Int = 10,
)

@Serializable
data class DonasiDto(
    val id: String,
    val donaturId: String,
    val namaDonatur: String,
    val nama: String,
    val kategori: String,
    val jumlah: String,
    val beratGram: Int,
    val catatan: String,
    val fotoUrl: String?,
    /** Alamat tepat, atau hanya wilayahnya kalau [lokasiTepat] false. */
    val alamatAmbil: String,
    val latitude: Double,
    val longitude: Double,
    /** Hanya terisi di daftar pangan terdekat (GET /donasi). */
    val jarakKm: Double? = null,
    val batasAmbil: String,
    /** TERSEDIA | DIPROSES | SELESAI | DIBATALKAN | HABIS | DIHAPUS */
    val status: String,
    val dibuatPada: String,
    val fotoDonatur: String? = null,
    /**
     * false = alamat dan titiknya disamarkan (±200 m). Alamat tepat hanya untuk donatur pemiliknya
     * dan penerima yang permintaannya sudah disetujui.
     */
    val lokasiTepat: Boolean = true,
    val patokan: String = "",
    val radiusKm: Int = 10,
    /** Permintaan yang belum dijawab. Hanya terisi untuk donatur pemiliknya. */
    val permintaanMenunggu: Int = 0,
    /** Banyak dilaporkan, jadi sementara tidak tampil ke penerima. */
    val disembunyikan: Boolean = false,
)

@Serializable
data class AjukanRequest(
    val catatan: String = "",
    val buktiUrl: String? = null,
)

@Serializable
data class PengajuanDto(
    val id: String,
    val donasiId: String,
    val penerimaId: String,
    val namaPenerima: String,
    val catatan: String,
    val buktiUrl: String?,
    /** MENUNGGU | DISETUJUI | DITOLAK | DITERIMA | DIBATALKAN | HABIS | TIDAK_DATANG */
    val status: String,
    /**
     * Nomor HP pihak lain (donatur untuk penerima, penerima untuk donatur).
     * Baru terisi setelah pengajuan disetujui, untuk tombol chat/telepon.
     */
    val noHpKontak: String? = null,
    val dibuatPada: String,
    val diperbaruiPada: String,
    /** Ikut dikirim di GET /pengajuan/saya supaya app tidak perlu request lagi. */
    val donasi: DonasiDto? = null,
    val fotoPenerima: String? = null,
    /** Penerima mengisi data KTP waktu daftar (dibaca di HP-nya, tidak diverifikasi ke Dukcapil). */
    val ktpTerisi: Boolean = false,
    /** Jarak penerima ke titik ambil, dari titik samaran. */
    val jarakKm: Double? = null,
    val wilayahPenerima: String = "",
    /** Dari "saya butuh pangan" milik penerima, kalau diisi. */
    val jumlahOrang: Int? = null,
)

@Serializable
data class RingkasanDonaturDto(
    /** Total berat donasi yang sudah selesai diterima. */
    val totalBeratGram: Long,
    val jumlahSelesai: Long,
    val jumlahAktif: Long,
)


@Serializable
data class UbahWaktuRequest(
    /** ISO-8601, sama dengan [BuatDonasiRequest.batasAmbil]. */
    val batasAmbil: String,
)
