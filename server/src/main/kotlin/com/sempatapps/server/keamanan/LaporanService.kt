package com.sempatapps.server.keamanan

import com.sempatapps.server.auth.ApiException
import com.sempatapps.server.auth.Pengguna
import com.sempatapps.server.db.Donasi
import com.sempatapps.server.db.JenisLaporan
import com.sempatapps.server.db.Laporan
import com.sempatapps.server.db.Pengajuan
import com.sempatapps.server.notifikasi.tambahNotifikasi
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Clock
import java.time.Duration
import java.util.UUID

@Serializable
data class LaporRequest(val alasan: String, val keterangan: String = "")

/**
 * Laporan dari pengguna. Pangan yang dilaporkan lebih dari [BATAS] orang berbeda langsung
 * disembunyikan dari pencarian sampai diperiksa pengelola (lihat AdminService). Tidak ada yang
 * terhapus otomatis: laporan bisa saja keliru atau iseng.
 */
class LaporanService(private val db: Database, private val clock: Clock = Clock.systemUTC()) {

    fun laporPangan(p: Pengguna, donasiId: UUID, req: LaporRequest) {
        transaction(db) {
            // Dikunci supaya dua laporan yang masuk bersamaan sama-sama terhitung.
            val d = Donasi.selectAll().where { Donasi.id eq donasiId }.forUpdate().singleOrNull()
                ?: throw ApiException(404, "Pangan tidak ditemukan")
            if (d[Donasi.donaturId] == p.id) throw ApiException(400, "Ini panganmu sendiri")
            val sudah = Laporan.selectAll().where {
                (Laporan.pelaporId eq p.id) and (Laporan.donasiId eq donasiId) and (Laporan.jenis eq JenisLaporan.PANGAN)
            }.any()
            if (sudah) throw ApiException(409, "Kamu sudah melaporkan pangan ini. Terima kasih.")
            simpan(p, JenisLaporan.PANGAN, req, donasiId, d[Donasi.donaturId])

            // Satu orang hanya bisa melapor sekali (dicek di atas), jadi jumlah laporan = jumlah orang.
            val pelapor = Laporan.selectAll().where {
                (Laporan.donasiId eq donasiId) and (Laporan.jenis eq JenisLaporan.PANGAN) and (Laporan.selesai eq false)
            }.count()
            if (pelapor > BATAS && !d[Donasi.disembunyikan]) {
                Donasi.update({ Donasi.id eq donasiId }) { it[disembunyikan] = true }
                tambahNotifikasi(
                    d[Donasi.donaturId], "Panganmu sedang diperiksa",
                    "${d[Donasi.nama]} dilaporkan beberapa orang, jadi sementara tidak tampil. Kami kabari hasilnya.",
                    clock.instant(), "donasi:$donasiId",
                )
            }
        }
    }

    /** Laporkan lawan bicara dari sebuah permintaan. Hanya untuk yang terlibat di permintaan itu. */
    fun laporOrang(p: Pengguna, pengajuanId: UUID, req: LaporRequest) {
        transaction(db) {
            val aju = Pengajuan.selectAll().where { Pengajuan.id eq pengajuanId }.singleOrNull()
                ?: throw ApiException(404, "Permintaan tidak ditemukan")
            val d = Donasi.selectAll().where { Donasi.id eq aju[Pengajuan.donasiId] }.single()
            val lawan = when (p.id) {
                aju[Pengajuan.penerimaId] -> d[Donasi.donaturId]
                d[Donasi.donaturId] -> aju[Pengajuan.penerimaId]
                else -> throw ApiException(404, "Permintaan tidak ditemukan")
            }
            val sudah = Laporan.selectAll().where {
                (Laporan.pelaporId eq p.id) and (Laporan.terlaporId eq lawan) and
                    (Laporan.jenis eq JenisLaporan.ORANG) and (Laporan.selesai eq false)
            }.any()
            if (sudah) throw ApiException(409, "Laporanmu sudah kami terima dan sedang diperiksa.")
            simpan(p, JenisLaporan.ORANG, req, d[Donasi.id], lawan)
        }
    }

    /** Pesan bebas ke pengelola, dari halaman "Hubungi kami". */
    fun mintaBantuan(p: Pengguna, req: LaporRequest) {
        if (req.keterangan.isBlank()) throw ApiException(400, "Tulis dulu masalahnya")
        transaction(db) {
            val sehari = clock.instant() - Duration.ofDays(1)
            val hariIni = Laporan.selectAll().where {
                (Laporan.pelaporId eq p.id) and (Laporan.jenis eq JenisLaporan.BANTUAN) and (Laporan.dibuatPada greater sehari)
            }.count()
            if (hariIni >= MAKS_BANTUAN_SEHARI) throw ApiException(429, "Pesanmu sudah banyak yang masuk hari ini. Kami baca dulu, ya.")
            simpan(p, JenisLaporan.BANTUAN, req, null, null)
        }
    }

    private fun simpan(p: Pengguna, jenis: String, req: LaporRequest, donasi: UUID?, terlapor: UUID?) {
        val alasan = req.alasan.trim().ifEmpty { throw ApiException(400, "Pilih alasannya dulu") }
        Laporan.insert {
            it[id] = UUID.randomUUID()
            it[Laporan.jenis] = jenis
            it[pelaporId] = p.id
            it[donasiId] = donasi
            it[terlaporId] = terlapor
            it[Laporan.alasan] = alasan.take(80)
            it[keterangan] = req.keterangan.trim().take(500)
            it[dibuatPada] = clock.instant()
        }
    }

    companion object {
        /** Disembunyikan kalau dilaporkan LEBIH dari sekian orang. */
        const val BATAS = 5
        private const val MAKS_BANTUAN_SEHARI = 5
    }
}
