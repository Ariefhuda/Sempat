package com.sempatapps.data.remote

import kotlinx.serialization.Serializable

// Bentuk data dari dan ke server. Isinya harus sama dengan folder server/ (auth/Dto.kt, donasi/Dto.kt, dst).

// ---------- Akun ----------

@Serializable
data class KirimOtpRequest(val noHp: String)

@Serializable
data class KirimOtpResponse(
    val berlakuDetik: Int,
    val kirimUlangDetik: Int,
    /** Hanya terisi kalau server dalam mode uji (OTP_DEV_MODE=true). */
    val kodeDev: String? = null,
)

@Serializable
data class CekOtpRequest(val noHp: String, val kode: String)

@Serializable
data class CekOtpResponse(val tokenVerifikasi: String)

@Serializable
data class LokasiDto(
    val latitude: Double,
    val longitude: Double,
    val alamat: String,
    val patokan: String = "",
)

@Serializable
data class DaftarRequest(
    val tokenVerifikasi: String,
    val peran: String,
    val nik: String,
    val nama: String,
    val tanggalLahir: String,
    val kabupatenKota: String,
    val lokasi: LokasiDto,
    val password: String,
)

@Serializable
data class MasukRequest(val noHp: String, val password: String)

@Serializable
data class UserDto(val id: String, val peran: String, val nama: String, val noHp: String)

@Serializable
data class SesiResponse(val token: String, val user: UserDto)

@Serializable
data class ProfilDto(
    val id: String,
    val peran: String,
    val nama: String,
    val noHp: String,
    /** NIK tersamar. Kosong = daftar tanpa KTP. */
    val nik: String,
    val tanggalLahir: String,
    val kabupatenKota: String,
    val lokasi: LokasiDto? = null,
    val fotoUrl: String? = null,
)

@Serializable
data class UbahNamaRequest(val nama: String)

/** Isi salah satu: [passwordLama], atau [kode] dari WhatsApp kalau lupa. */
@Serializable
data class GantiPasswordRequest(val passwordBaru: String, val passwordLama: String? = null, val kode: String? = null)

@Serializable
data class HapusAkunRequest(val password: String)

/** Laporan pangan, laporan orang, dan pesan ke pengelola memakai bentuk yang sama. */
@Serializable
data class LaporRequest(val alasan: String, val keterangan: String = "")

@Serializable
data class PerangkatRequest(val token: String)

@Serializable
data class FotoTersimpan(val url: String)

// ---------- Donasi dan permintaan ----------

@Serializable
data class BuatDonasiRequest(
    val nama: String,
    val kategori: String,
    val jumlah: String,
    val beratGram: Int,
    val batasAmbil: String,
    val catatan: String = "",
    val fotoUrl: String? = null,
    val lokasi: LokasiDto? = null,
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
    val fotoUrl: String? = null,
    /** Alamat tepat, atau hanya wilayahnya kalau [lokasiTepat] false. */
    val alamatAmbil: String,
    val latitude: Double,
    val longitude: Double,
    val jarakKm: Double? = null,
    val batasAmbil: String,
    /** TERSEDIA | DIPROSES | SELESAI | DIBATALKAN | HABIS | DIHAPUS */
    val status: String,
    val dibuatPada: String,
    val fotoDonatur: String? = null,
    val lokasiTepat: Boolean = true,
    val patokan: String = "",
    val radiusKm: Int = 10,
    val permintaanMenunggu: Int = 0,
    /** Banyak dilaporkan, jadi sementara tidak tampil ke penerima. */
    val disembunyikan: Boolean = false,
)

@Serializable
data class UbahWaktuRequest(val batasAmbil: String)

@Serializable
data class RingkasanDonaturDto(val totalBeratGram: Long, val jumlahSelesai: Long, val jumlahAktif: Long)

@Serializable
data class AjukanRequest(val catatan: String = "")

@Serializable
data class PengajuanDto(
    val id: String,
    val donasiId: String,
    val penerimaId: String,
    val namaPenerima: String,
    val catatan: String,
    /** MENUNGGU | DISETUJUI | DITOLAK | DITERIMA | DIBATALKAN | HABIS | TIDAK_DATANG */
    val status: String,
    val noHpKontak: String? = null,
    val dibuatPada: String,
    val diperbaruiPada: String,
    val donasi: DonasiDto? = null,
    val fotoPenerima: String? = null,
    val ktpTerisi: Boolean = false,
    val jarakKm: Double? = null,
    val wilayahPenerima: String = "",
    val jumlahOrang: Int? = null,
)

// ---------- Sekitar ----------

@Serializable
data class OrangSekitarDto(
    val id: String,
    val nama: String,
    val peran: String,
    val fotoUrl: String? = null,
    /** Titik perkiraan (±200 m), bukan alamat tepat. */
    val latitude: Double,
    val longitude: Double,
    val jarakKm: Double,
    val wilayah: String,
    val ringkas: String,
    val keterangan: String = "",
    val donasiIds: List<String> = emptyList(),
)

@Serializable
data class KebutuhanDto(
    val kategori: String,
    val jumlahOrang: Int,
    val keterangan: String = "",
    val aktif: Boolean = true,
)

// ---------- Chat dan notifikasi ----------

@Serializable
data class KirimPesanRequest(val isi: String)

@Serializable
data class PesanDto(
    val id: String,
    val dariSaya: Boolean,
    val isi: String,
    val dibaca: Boolean,
    val dibuatPada: String,
)

@Serializable
data class PercakapanDto(
    val pengajuanId: String,
    val donasiId: String,
    val lawanId: String,
    val namaLawan: String,
    val fotoLawan: String? = null,
    val noHpLawan: String,
    val namaPangan: String,
    val status: String,
    val pesanTerakhir: String? = null,
    val waktuTerakhir: String,
    val belumDibaca: Int,
)

@Serializable
data class IsiPercakapanDto(val percakapan: PercakapanDto, val pesan: List<PesanDto>)

@Serializable
data class NotifikasiDto(
    val id: String,
    val judul: String,
    val pesan: String,
    val dibaca: Boolean,
    val dibuatPada: String,
    /** "donasi:<id>" atau "pengajuan:<id>": layar yang dibuka waktu ditekan. */
    val tujuan: String? = null,
)

// ---------- Saran AI ----------

@Serializable
data class SaranPanganDto(
    /** TIDAK_TERLIHAT_RUSAK | CEK_LAGI | TAMPAK_RUSAK | BUKAN_MAKANAN */
    val hasil: String,
    val alasan: String,
    val saran: String,
)

@Serializable
internal data class ErrorResponse(val pesan: String)
