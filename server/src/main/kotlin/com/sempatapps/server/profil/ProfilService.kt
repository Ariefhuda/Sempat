package com.sempatapps.server.profil

import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import com.sempatapps.server.donasi.DonasiService
import com.sempatapps.server.db.StatusAkun
import com.sempatapps.server.db.Perangkat
import com.sempatapps.server.db.Notifikasi
import com.sempatapps.server.db.Kebutuhan
import com.sempatapps.server.db.Donasi
import com.sempatapps.server.auth.ApiException
import com.sempatapps.server.auth.LokasiDto
import com.sempatapps.server.db.Lokasi
import com.sempatapps.server.db.Users
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.upsert
import com.sempatapps.server.foto.FotoService
import com.sempatapps.server.sekitar.rapikanNama
import java.time.format.DateTimeFormatter
import java.util.UUID

@Serializable
data class ProfilDto(
    val id: String,
    val peran: String,
    val nama: String,
    val noHp: String,
    /** NIK tersamar, mis. "1271 •••• •••• 0001". NIK utuh tidak pernah disimpan. Kosong = daftar tanpa KTP. */
    val nik: String,
    /** dd-MM-yyyy, kosong kalau tidak diisi. */
    val tanggalLahir: String,
    val kabupatenKota: String,
    val lokasi: LokasiDto?,
    /** Alamat foto profil ("/foto/<uuid>.jpg"), digabung dengan alamat server di app. null = belum ada. */
    val fotoUrl: String? = null,
)

class ProfilService(private val db: Database) {

    fun ambil(userId: UUID): ProfilDto = transaction(db) {
        val u = Users.selectAll().where { Users.id eq userId }.singleOrNull()
            ?: throw ApiException(401, "Akun tidak ditemukan. Silakan masuk lagi.")
        ProfilDto(
            id = userId.toString(),
            peran = u[Users.peran],
            nama = u[Users.nama].rapikanNama(),
            noHp = u[Users.noHp],
            nik = u[Users.nikTampil].orEmpty(),
            tanggalLahir = u[Users.tanggalLahir]?.format(FORMAT_TANGGAL).orEmpty(),
            kabupatenKota = u[Users.kabupatenKota].rapikanNama(),
            lokasi = lokasi(userId),
            fotoUrl = u[Users.fotoProfil],
        )
    }

    /** Ganti foto profil. Foto lama dihapus dari disk. */
    fun gantiFoto(userId: UUID, isi: ByteArray, foto: FotoService): ProfilDto {
        val baru = foto.simpan(isi)
        val lama = transaction(db) {
            val lama = Users.selectAll().where { Users.id eq userId }.singleOrNull()?.get(Users.fotoProfil)
            Users.update({ Users.id eq userId }) { it[fotoProfil] = baru }
            lama
        }
        foto.hapus(lama)
        return ambil(userId)
    }

    /** Hapus foto profil (kembali ke avatar bawaan). */
    fun hapusFoto(userId: UUID, foto: FotoService): ProfilDto {
        val lama = transaction(db) {
            val lama = Users.selectAll().where { Users.id eq userId }.singleOrNull()?.get(Users.fotoProfil)
            Users.update({ Users.id eq userId }) { it[fotoProfil] = null }
            lama
        }
        foto.hapus(lama)
        return ambil(userId)
    }

    fun ubahNama(userId: UUID, nama: String): ProfilDto {
        val bersih = nama.trim().replace(Regex("\\s+"), " ")
        if (bersih.count(Char::isLetter) < 2) throw ApiException(400, "Nama minimal dua huruf")
        transaction(db) { Users.update({ Users.id eq userId }) { it[Users.nama] = bersih.take(100) } }
        return ambil(userId)
    }

    /**
     * Hapus akun atas permintaan orangnya. Barisnya dipertahankan tanpa data pribadi, supaya riwayat
     * orang yang pernah menerima atau memberi pangan kepadanya tidak rusak. Nomor HP-nya bisa dipakai daftar lagi.
     */
    fun hapusAkun(userId: UUID, donasi: DonasiService, foto: FotoService) {
        val berkas = transaction(db) {
            donasi.hentikanSemua(userId, "Pemilik akunnya berhenti memakai SemPat.")
            val u = Users.selectAll().where { Users.id eq userId }.single()
            val fotoPangan = Donasi.selectAll().where { Donasi.donaturId eq userId }.map { it[Donasi.fotoUrl] }
            Donasi.update({ Donasi.donaturId eq userId }) {
                it[alamatAmbil] = "-"
                it[patokan] = ""
                it[latitude] = 0.0
                it[longitude] = 0.0
                it[fotoUrl] = null
            }
            Lokasi.deleteWhere { Lokasi.userId eq userId }
            Kebutuhan.deleteWhere { Kebutuhan.userId eq userId }
            Perangkat.deleteWhere { Perangkat.userId eq userId }
            Notifikasi.deleteWhere { Notifikasi.userId eq userId }
            Users.update({ Users.id eq userId }) {
                it[nama] = "Akun dihapus"
                it[noHp] = "x" + userId.toString().filter { c -> c != '-' }.take(19)
                it[nikHash] = null
                it[nikTampil] = null
                it[tanggalLahir] = null
                it[kabupatenKota] = "-"
                it[passwordHash] = "-"
                it[fotoProfil] = null
                it[status] = StatusAkun.DIHAPUS
            }
            fotoPangan + u[Users.fotoProfil]
        }
        berkas.forEach(foto::hapus)
    }

    fun ubahLokasi(userId: UUID, lokasi: LokasiDto): ProfilDto {
        validasiLokasi(lokasi)
        transaction(db) {
            Lokasi.upsert {
                it[Lokasi.userId] = userId
                it[latitude] = lokasi.latitude
                it[longitude] = lokasi.longitude
                it[alamat] = lokasi.alamat.trim().take(255)
                it[patokan] = lokasi.patokan.trim().take(255)
            }
        }
        return ambil(userId)
    }

    companion object {
        private val FORMAT_TANGGAL = DateTimeFormatter.ofPattern("dd-MM-yyyy")

        /** Harus dipanggil di dalam transaction. */
        fun lokasi(userId: UUID): LokasiDto? =
            Lokasi.selectAll().where { Lokasi.userId eq userId }.singleOrNull()?.let {
                LokasiDto(it[Lokasi.latitude], it[Lokasi.longitude], it[Lokasi.alamat], it[Lokasi.patokan])
            }
    }
}

fun validasiLokasi(lokasi: LokasiDto) {
    if (lokasi.latitude !in -90.0..90.0 || lokasi.longitude !in -180.0..180.0) {
        throw ApiException(400, "Lokasi tidak valid")
    }
    if (lokasi.alamat.isBlank()) throw ApiException(400, "Alamat wajib diisi")
}
