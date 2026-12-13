package com.sempatapps.server.chat

import com.sempatapps.server.db.StatusAkun
import com.sempatapps.server.auth.ApiException
import com.sempatapps.server.auth.Pengguna
import com.sempatapps.server.db.Donasi
import com.sempatapps.server.db.Pengajuan
import com.sempatapps.server.db.Pesan
import com.sempatapps.server.db.StatusPengajuan
import com.sempatapps.server.db.Users
import com.sempatapps.server.push.IsiPush
import com.sempatapps.server.push.Push
import com.sempatapps.server.sekitar.rapikanNama
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

@Serializable
data class KirimPesanRequest(val isi: String)

@Serializable
data class PesanDto(
    val id: String,
    /** true = dikirim oleh yang sedang login (balon di kanan). */
    val dariSaya: Boolean,
    val isi: String,
    /** Sudah dibaca lawan bicara. */
    val dibaca: Boolean,
    val dibuatPada: String,
)

/** Satu baris di daftar chat, juga kepala layar chat. */
@Serializable
data class PercakapanDto(
    val pengajuanId: String,
    val donasiId: String,
    val lawanId: String,
    val namaLawan: String,
    val fotoLawan: String?,
    val noHpLawan: String,
    val namaPangan: String,
    /** DISETUJUI | DITERIMA */
    val status: String,
    val pesanTerakhir: String?,
    val waktuTerakhir: String,
    val belumDibaca: Int,
)

@Serializable
data class IsiPercakapanDto(val percakapan: PercakapanDto, val pesan: List<PesanDto>)

/** Chat antara donatur dan penerima. Baru terbuka setelah donatur menyetujui permintaannya. */
class ChatService(private val db: Database, private val clock: Clock = Clock.systemUTC()) {

    fun daftar(p: Pengguna): List<PercakapanDto> = transaction(db) {
        pengajuanDanDonasi()
            .where {
                (Pengajuan.status inList StatusPengajuan.TERHUBUNG) and
                    ((Pengajuan.penerimaId eq p.id) or (Donasi.donaturId eq p.id))
            }
            .map { kePercakapan(p, it) }
            .sortedByDescending { Instant.parse(it.waktuTerakhir) }
    }

    /** Isi chat, sekaligus menandai pesan lawan sebagai dibaca. */
    fun buka(p: Pengguna, pengajuanId: UUID): IsiPercakapanDto = transaction(db) {
        val r = wajibAnggota(p, pengajuanId)
        Pesan.update({ (Pesan.pengajuanId eq pengajuanId) and (Pesan.pengirimId neq p.id) and (Pesan.dibaca eq false) }) {
            it[dibaca] = true
        }
        val pesan = Pesan.selectAll().where { Pesan.pengajuanId eq pengajuanId }
            .orderBy(Pesan.dibuatPada, SortOrder.DESC)
            .limit(MAKS_PESAN)
            .map { kePesanDto(p, it) }
            .reversed()
        IsiPercakapanDto(kePercakapan(p, r), pesan)
    }

    fun kirim(p: Pengguna, pengajuanId: UUID, isi: String): PesanDto {
        val teks = isi.trim()
        if (teks.isEmpty()) throw ApiException(400, "Pesan masih kosong")
        if (teks.length > 1000) throw ApiException(400, "Pesan terlalu panjang (maksimal 1000 huruf)")
        val id = UUID.randomUUID()
        return transaction(db) {
            val r = wajibAnggota(p, pengajuanId)
            Pesan.insert {
                it[Pesan.id] = id
                it[Pesan.pengajuanId] = pengajuanId
                it[pengirimId] = p.id
                it[Pesan.isi] = teks
                it[dibuatPada] = clock.instant().truncatedTo(ChronoUnit.MILLIS)
            }
            val lawan = if (r[Pengajuan.penerimaId] == p.id) r[Donasi.donaturId] else r[Pengajuan.penerimaId]
            val namaSaya = Users.selectAll().where { Users.id eq p.id }.single()[Users.nama].rapikanNama()
            Push.setelahTersimpan(lawan, IsiPush(namaSaya, teks.take(200), "chat:$pengajuanId"))
            kePesanDto(p, Pesan.selectAll().where { Pesan.id eq id }.single())
        }
    }

    private fun pengajuanDanDonasi() = Pengajuan.innerJoin(Donasi, { donasiId }, { id }).selectAll()

    private fun wajibAnggota(p: Pengguna, pengajuanId: UUID): ResultRow {
        val r = pengajuanDanDonasi().where { Pengajuan.id eq pengajuanId }.singleOrNull()
        // Bukan anggota = dijawab sama dengan "tidak ada", supaya id orang lain tidak bisa dicek-cek.
        if (r == null || (r[Pengajuan.penerimaId] != p.id && r[Donasi.donaturId] != p.id)) {
            throw ApiException(404, "Chat tidak ditemukan")
        }
        if (r[Pengajuan.status] !in StatusPengajuan.TERHUBUNG) {
            throw ApiException(409, "Chat terbuka setelah permintaan disetujui donatur")
        }
        return r
    }

    private fun kePercakapan(p: Pengguna, r: ResultRow): PercakapanDto {
        val lawanId = if (r[Pengajuan.penerimaId] == p.id) r[Donasi.donaturId] else r[Pengajuan.penerimaId]
        val lawan = Users.selectAll().where { Users.id eq lawanId }.single()
        val id = r[Pengajuan.id]
        val terakhir = Pesan.selectAll().where { Pesan.pengajuanId eq id }
            .orderBy(Pesan.dibuatPada, SortOrder.DESC).limit(1).singleOrNull()
        return PercakapanDto(
            pengajuanId = id.toString(),
            donasiId = r[Donasi.id].toString(),
            lawanId = lawanId.toString(),
            namaLawan = lawan[Users.nama].rapikanNama(),
            fotoLawan = lawan[Users.fotoProfil],
            // Akun yang sudah dihapus tidak punya nomor lagi.
            noHpLawan = lawan[Users.noHp].takeIf { lawan[Users.status] != StatusAkun.DIHAPUS }.orEmpty(),
            namaPangan = r[Donasi.nama],
            status = r[Pengajuan.status],
            pesanTerakhir = terakhir?.get(Pesan.isi),
            waktuTerakhir = (terakhir?.get(Pesan.dibuatPada) ?: r[Pengajuan.diperbaruiPada]).toString(),
            belumDibaca = Pesan.selectAll()
                .where { (Pesan.pengajuanId eq id) and (Pesan.pengirimId neq p.id) and (Pesan.dibaca eq false) }
                .count().toInt(),
        )
    }

    private fun kePesanDto(p: Pengguna, r: ResultRow) = PesanDto(
        id = r[Pesan.id].toString(),
        dariSaya = r[Pesan.pengirimId] == p.id,
        isi = r[Pesan.isi],
        dibaca = r[Pesan.dibaca],
        dibuatPada = r[Pesan.dibuatPada].toString(),
    )

    private companion object {
        const val MAKS_PESAN = 300
    }
}
