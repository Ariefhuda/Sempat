package com.sempatapps.server.sekitar

import com.sempatapps.server.auth.ApiException
import com.sempatapps.server.auth.Pengguna
import com.sempatapps.server.db.Donasi
import com.sempatapps.server.db.Kebutuhan
import com.sempatapps.server.db.Lokasi
import com.sempatapps.server.db.StatusDonasi
import com.sempatapps.server.db.Users
import com.sempatapps.server.donasi.DonasiService.Companion.jarakKm
import com.sempatapps.server.profil.ProfilService
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.upsert
import java.time.Clock
import java.util.UUID

/** Satu orang di peta Sekitar, lengkap dengan foto profilnya. */
@Serializable
data class OrangSekitarDto(
    val id: String,
    val nama: String,
    /** DONOR atau RECIPIENT */
    val peran: String,
    val fotoUrl: String?,
    /** Titik perkiraan (±200 m), bukan alamat tepat. */
    val latitude: Double,
    val longitude: Double,
    val jarakKm: Double,
    val wilayah: String,
    /** Satu baris untuk kartu, mis. "2 pangan tersedia" atau "Makanan Siap Saji untuk 4 orang". */
    val ringkas: String,
    val keterangan: String = "",
    /** Pangan yang bisa diminta (hanya untuk donatur). */
    val donasiIds: List<String> = emptyList(),
)

@Serializable
data class KebutuhanDto(
    val kategori: String,
    val jumlahOrang: Int,
    val keterangan: String = "",
    val aktif: Boolean = true,
)

class SekitarService(private val db: Database, private val clock: Clock = Clock.systemUTC()) {

    /**
     * Orang di sekitar titik [lat],[lng] (default: lokasi di profil).
     * Donatur melihat penerima yang menyalakan "saya butuh pangan"; penerima melihat donatur
     * yang punya pangan tersedia. Orang lain tidak ditampilkan sama sekali.
     */
    fun orang(p: Pengguna, lat: Double?, lng: Double?, radiusKm: Double): List<OrangSekitarDto> = transaction(db) {
        val (asalLat, asalLng) = titikAsal(p, lat, lng)
        val semua = if (p.donatur) penerimaButuh(p, asalLat, asalLng) else donaturBerbagi(p, asalLat, asalLng)
        semua.filter { it.jarakKm <= radiusKm }.sortedBy { it.jarakKm }.take(MAKS)
    }

    private fun penerimaButuh(p: Pengguna, lat: Double, lng: Double): List<OrangSekitarDto> =
        Kebutuhan.innerJoin(Users, { userId }, { id }).innerJoin(Lokasi, { Users.id }, { userId })
            .selectAll()
            .where { (Kebutuhan.aktif eq true) and (Users.id neq p.id) }
            .map {
                keDto(it, lat, lng).copy(
                    ringkas = "${it[Kebutuhan.kategori]} untuk ${it[Kebutuhan.jumlahOrang]} orang",
                    keterangan = it[Kebutuhan.keterangan],
                )
            }

    private fun donaturBerbagi(p: Pengguna, lat: Double, lng: Double): List<OrangSekitarDto> =
        Donasi.innerJoin(Users, { donaturId }, { id }).innerJoin(Lokasi, { Users.id }, { userId })
            .selectAll()
            .where {
                (Donasi.status eq StatusDonasi.TERSEDIA) and (Donasi.batasAmbil greater clock.instant()) and
                    (Users.id neq p.id) and (Donasi.disembunyikan eq false)
            }
            .groupBy { it[Users.id] }
            .map { (_, baris) ->
                val dto = keDto(baris.first(), lat, lng)
                // Hanya pangan yang memang ditawarkan sampai sejauh pengguna ini.
                val terjangkau = baris.filter { it[Donasi.radiusKm] >= dto.jarakKm }
                dto.copy(
                    ringkas = "${terjangkau.size} pangan tersedia",
                    keterangan = terjangkau.joinToString(", ") { it[Donasi.nama] }.take(200),
                    donasiIds = terjangkau.map { it[Donasi.id].toString() },
                )
            }
            .filter { it.donasiIds.isNotEmpty() }

    private fun keDto(r: ResultRow, lat: Double, lng: Double): OrangSekitarDto {
        val (samarLat, samarLng) = titikSamar(r[Users.id], r[Lokasi.latitude], r[Lokasi.longitude])
        return OrangSekitarDto(
            id = r[Users.id].toString(),
            nama = r[Users.nama].rapikanNama(),
            peran = r[Users.peran],
            fotoUrl = r[Users.fotoProfil],
            latitude = samarLat,
            longitude = samarLng,
            jarakKm = jarakKm(lat, lng, samarLat, samarLng),
            wilayah = wilayahDari(r[Lokasi.alamat], r[Users.kabupatenKota]),
            ringkas = "",
        )
    }

    private fun titikAsal(p: Pengguna, lat: Double?, lng: Double?): Pair<Double, Double> {
        if (lat != null && lng != null) return lat to lng
        val lokasi = ProfilService.lokasi(p.id) ?: throw ApiException(400, "Isi lokasimu dulu")
        return lokasi.latitude to lokasi.longitude
    }

    fun kebutuhan(userId: UUID): KebutuhanDto? = transaction(db) {
        Kebutuhan.selectAll().where { Kebutuhan.userId eq userId }.singleOrNull()?.let {
            KebutuhanDto(it[Kebutuhan.kategori], it[Kebutuhan.jumlahOrang], it[Kebutuhan.keterangan], it[Kebutuhan.aktif])
        }
    }

    fun ubahKebutuhan(p: Pengguna, baru: KebutuhanDto): KebutuhanDto {
        p.wajibPenerima()
        val kategori = baru.kategori.trim().ifEmpty { throw ApiException(400, "Pilih jenis pangan yang dibutuhkan") }
        if (baru.jumlahOrang !in 1..500) throw ApiException(400, "Jumlah orang tidak valid")
        transaction(db) {
            Kebutuhan.upsert {
                it[userId] = p.id
                it[Kebutuhan.kategori] = kategori.take(50)
                it[jumlahOrang] = baru.jumlahOrang
                it[keterangan] = baru.keterangan.trim().take(300)
                it[aktif] = baru.aktif
                it[diperbaruiPada] = clock.instant()
            }
        }
        return kebutuhan(p.id)!!
    }

    private companion object {
        const val MAKS = 60
    }
}
