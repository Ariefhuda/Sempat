package com.sempatapps.server.foto

import com.sempatapps.server.auth.ApiException
import java.io.File
import java.util.UUID

/**
 * Menyimpan foto (profil, pangan donasi, bukti pengajuan) sebagai file di [folder].
 *
 * Database hanya menyimpan alamatnya, mis. "/foto/3f2c….jpg" (kolom users.foto_profil,
 * donasi.foto_url, pengajuan.bukti_url). File tidak disimpan di MySQL supaya database tetap kecil
 * dan cepat di-backup. Di Docker, [folder] adalah volume `foto-data` (lihat docker-compose.yml).
 *
 * Nama file acak (UUID), jadi alamatnya tidak bisa ditebak dan aman dibuka tanpa token
 * (app memuat gambar lewat Coil yang tidak mengirim header Authorization).
 */
class FotoService(private val folder: File) {

    init {
        folder.mkdirs()
    }

    /** Simpan foto, kembalikan alamatnya ("/foto/<nama>"). */
    fun simpan(isi: ByteArray): String {
        if (isi.isEmpty()) throw ApiException(400, "Foto kosong")
        if (isi.size > MAKS_BYTE) throw ApiException(413, "Ukuran foto maksimal 3 MB")
        val ekstensi = jenis(isi) ?: throw ApiException(415, "Format foto harus JPG, PNG, atau WEBP")
        val nama = "${UUID.randomUUID()}.$ekstensi"
        File(folder, nama).writeBytes(isi)
        return "$AWALAN$nama"
    }

    /** Hapus foto lama (mis. waktu ganti foto profil). Alamat yang bukan milik server ini diabaikan. */
    fun hapus(alamat: String?) {
        val nama = alamat?.removePrefix(AWALAN)?.takeIf { it != alamat } ?: return
        file(nama)?.delete()
    }

    /** File untuk `GET /foto/{nama}`, atau null kalau nama tidak valid / tidak ada. */
    fun file(nama: String): File? {
        if (!NAMA_VALID.matches(nama)) return null
        return File(folder, nama).takeIf { it.isFile }
    }

    companion object {
        const val AWALAN = "/foto/"
        const val MAKS_BYTE = 3 * 1024 * 1024
        private val NAMA_VALID = Regex("^[0-9a-f-]{36}\\.(jpg|png|webp)$")

        /** Cek isi file (bukan nama/ekstensi kiriman app), supaya yang tersimpan pasti gambar. */
        fun jenis(b: ByteArray): String? = when {
            b.size > 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() && b[2] == 0xFF.toByte() -> "jpg"
            b.size > 8 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte() && b[3] == 'G'.code.toByte() -> "png"
            b.size > 12 && String(b, 0, 4) == "RIFF" && String(b, 8, 4) == "WEBP" -> "webp"
            else -> null
        }
    }
}
