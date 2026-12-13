package com.sempatapps.server.donasi

import com.sempatapps.server.db.Donasi
import com.sempatapps.server.db.Pengajuan
import com.sempatapps.server.db.StatusDonasi
import com.sempatapps.server.db.StatusPengajuan
import com.sempatapps.server.db.Users
import com.sempatapps.server.notifikasi.tambahNotifikasi
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.JoinType
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Pekerjaan berkala, supaya tidak ada pangan atau permintaan yang menggantung selamanya:
 *
 * - waktu ambil lewat dan belum ada yang disetujui: donasi HABIS, permintaan yang menunggu ikut HABIS;
 * - kurang dari 1 jam lagi: penerima diingatkan untuk berangkat;
 * - lewat 1 jam dan belum ada kabar: donatur ditanya apakah pangannya sudah diambil.
 */
class PenjagaWaktu(private val db: Database, private val clock: Clock = Clock.systemUTC()) {
    private val log = LoggerFactory.getLogger(PenjagaWaktu::class.java)

    fun mulai() {
        val jadwal = Executors.newSingleThreadScheduledExecutor { Thread(it, "penjaga-waktu").apply { isDaemon = true } }
        jadwal.scheduleWithFixedDelay({
            // Tanpa runCatching, satu kegagalan (mis. database putus sebentar) menghentikan jadwalnya.
            runCatching { periksa() }.onFailure { log.error("Penjaga waktu gagal", it) }
        }, 1, 2, TimeUnit.MINUTES)
    }

    fun periksa() {
        tutupYangHabis()
        // Donatur lebih dulu: yang sudah lewat jauh tidak perlu lagi mengingatkan penerimanya.
        tanyaDonatur()
        ingatkanPenerima()
    }

    private fun tutupYangHabis() {
        val sekarang = clock.instant()
        val calon = transaction(db) {
            Donasi.join(Users, JoinType.INNER, Donasi.donaturId, Users.id).selectAll()
                // Pangan akun contoh diperpanjang sendiri oleh DataContoh.
                .where { (Donasi.status eq StatusDonasi.TERSEDIA) and (Donasi.batasAmbil less sekarang) and (Users.contoh eq false) }
                .map { it[Donasi.id] }
        }
        calon.forEach { id ->
            transaction(db) {
                val d = kunci(id)
                if (d[Donasi.status] != StatusDonasi.TERSEDIA || d[Donasi.batasAmbil] >= sekarang) return@transaction
                Donasi.update({ Donasi.id eq id }) {
                    it[status] = StatusDonasi.HABIS
                    it[diperbaruiPada] = sekarang
                }
                val menunggu = Pengajuan.selectAll()
                    .where { (Pengajuan.donasiId eq id) and (Pengajuan.status eq StatusPengajuan.MENUNGGU) }.toList()
                menunggu.forEach { aju ->
                    Pengajuan.update({ Pengajuan.id eq aju[Pengajuan.id] }) {
                        it[status] = StatusPengajuan.HABIS
                        it[diperbaruiPada] = sekarang
                    }
                    tambahNotifikasi(
                        aju[Pengajuan.penerimaId], "Waktu ambilnya sudah habis",
                        "Donatur belum sempat menjawab untuk ${d[Donasi.nama]}. Coba pangan lain di dekatmu.",
                        sekarang, "pengajuan:${aju[Pengajuan.id]}",
                    )
                }
                tambahNotifikasi(
                    d[Donasi.donaturId], "Waktu ambil sudah habis",
                    "${d[Donasi.nama]} tidak tampil lagi. Kalau masih layak, kamu bisa menambah waktunya.", sekarang, "donasi:$id",
                )
            }
        }
    }

    private fun ingatkanPenerima() = sekaliPerDonasi(nomor = 1) { d, aju, sekarang ->
        val batas = d[Donasi.batasAmbil]
        // Baru saja disetujui = penerimanya baru menerima notifikasi itu, tidak perlu diingatkan lagi.
        val baruDisetujui = aju[Pengajuan.diperbaruiPada] > sekarang - Duration.ofMinutes(15)
        val waktunya = batas > sekarang && batas <= sekarang + Duration.ofHours(1) && !baruDisetujui
        if (waktunya) {
            tambahNotifikasi(
                aju[Pengajuan.penerimaId], "Jangan lupa ambil panganmu",
                "${d[Donasi.nama]} harus diambil kurang dari 1 jam lagi.", sekarang, "pengajuan:${aju[Pengajuan.id]}",
            )
        }
        waktunya
    }

    private fun tanyaDonatur() = sekaliPerDonasi(nomor = 2) { d, aju, sekarang ->
        val waktunya = d[Donasi.batasAmbil] + Duration.ofHours(1) <= sekarang
        if (waktunya) {
            tambahNotifikasi(
                d[Donasi.donaturId], "Pangannya sudah diambil?",
                "Waktu ambil ${d[Donasi.nama]} sudah lewat. Buka untuk menandai sudah diambil atau tidak datang.",
                sekarang, "pengajuan:${aju[Pengajuan.id]}",
            )
        }
        waktunya
    }

    /** Tiap pengingat hanya dikirim sekali: [nomor]-nya dicatat di donasi begitu [kirim] mengembalikan true. */
    private fun sekaliPerDonasi(nomor: Int, kirim: (donasi: ResultRow, pengajuan: ResultRow, sekarang: Instant) -> Boolean) {
        val sekarang = clock.instant()
        val sebentarLagi = sekarang + Duration.ofHours(1)
        val calon = transaction(db) {
            Donasi.selectAll().where {
                (Donasi.status eq StatusDonasi.DIPROSES) and (Donasi.pengingat less nomor) and (Donasi.batasAmbil lessEq sebentarLagi)
            }.map { it[Donasi.id] }
        }
        calon.forEach { id ->
            transaction(db) {
                val d = kunci(id)
                if (d[Donasi.status] != StatusDonasi.DIPROSES || d[Donasi.pengingat] >= nomor) return@transaction
                val aju = Pengajuan.selectAll()
                    .where { (Pengajuan.donasiId eq id) and (Pengajuan.status eq StatusPengajuan.DISETUJUI) }.firstOrNull()
                    ?: return@transaction
                if (kirim(d, aju, sekarang)) Donasi.update({ Donasi.id eq id }) { it[pengingat] = nomor }
            }
        }
    }

    private fun kunci(id: UUID) = Donasi.selectAll().where { Donasi.id eq id }.forUpdate().single()
}
