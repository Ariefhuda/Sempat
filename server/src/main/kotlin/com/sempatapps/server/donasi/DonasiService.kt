package com.sempatapps.server.donasi

import com.sempatapps.server.auth.ApiException
import com.sempatapps.server.auth.LokasiDto
import com.sempatapps.server.auth.Pengguna
import com.sempatapps.server.db.Donasi
import com.sempatapps.server.db.Kebutuhan
import com.sempatapps.server.db.Lokasi
import com.sempatapps.server.db.Pengajuan
import com.sempatapps.server.db.StatusDonasi
import com.sempatapps.server.db.StatusPengajuan
import com.sempatapps.server.db.Users
import com.sempatapps.server.notifikasi.tambahNotifikasi
import com.sempatapps.server.profil.ProfilService
import com.sempatapps.server.profil.validasiLokasi
import com.sempatapps.server.sekitar.rapikanNama
import com.sempatapps.server.sekitar.titikSamar
import com.sempatapps.server.sekitar.wilayahDari
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.util.UUID
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Alur satu donasi:
 *
 *   donatur buat donasi ............................ donasi TERSEDIA
 *   penerima ajukan ................................ pengajuan MENUNGGU
 *   donatur setujui satu pengajuan ................. pengajuan DISETUJUI, donasi DIPROSES,
 *                                                    pengajuan lain yang menunggu jadi DITOLAK
 *   penerima konfirmasi sudah terima ............... pengajuan DITERIMA, donasi SELESAI
 *
 * Batal: donatur bisa batalkan donasi selama belum SELESAI; penerima bisa batalkan pengajuannya
 * selama MENUNGGU/DISETUJUI (kalau sudah disetujui, donasi kembali TERSEDIA).
 *
 * Penerima tidak datang, atau lupa menekan "Sudah kuambil": donatur yang menutupnya lewat [serahkan]
 * dan [tidakDatang]. Waktu ambil yang lewat ditutup sendiri oleh PenjagaWaktu.
 */
class DonasiService(private val db: Database, private val clock: Clock = Clock.systemUTC()) {

    // ---------- Donasi ----------

    fun buat(p: Pengguna, req: BuatDonasiRequest): DonasiDto {
        p.wajibDonatur()
        val nama = req.nama.trim().ifEmpty { throw ApiException(400, "Nama pangan wajib diisi") }
        val kategori = req.kategori.trim().ifEmpty { throw ApiException(400, "Kategori wajib diisi") }
        val jumlah = req.jumlah.trim().ifEmpty { throw ApiException(400, "Jumlah wajib diisi") }
        if (req.beratGram !in 1..1_000_000) throw ApiException(400, "Berat tidak valid")
        val sekarang = clock.instant()
        val batasAmbil = parseWaktu(req.batasAmbil)
        if (batasAmbil <= sekarang) throw ApiException(400, "Batas waktu ambil harus di masa depan")
        if (req.radiusKm !in 1..10) throw ApiException(400, "Jarak penawaran harus 1 sampai 10 km")
        req.lokasi?.let(::validasiLokasi)

        val id = UUID.randomUUID()
        transaction(db) {
            val lokasi: LokasiDto = req.lokasi ?: ProfilService.lokasi(p.id)
                ?: throw ApiException(400, "Isi lokasi pengambilan dulu")
            Donasi.insert {
                it[Donasi.id] = id
                it[donaturId] = p.id
                it[Donasi.nama] = nama.take(100)
                it[Donasi.kategori] = kategori.take(50)
                it[Donasi.jumlah] = jumlah.take(50)
                it[beratGram] = req.beratGram
                it[catatan] = req.catatan.trim().take(500)
                it[fotoUrl] = req.fotoUrl?.take(500)
                it[alamatAmbil] = lokasi.alamat.trim().take(255)
                it[patokan] = lokasi.patokan.trim().take(255)
                it[latitude] = lokasi.latitude
                it[longitude] = lokasi.longitude
                it[Donasi.batasAmbil] = batasAmbil
                it[radiusKm] = req.radiusKm
                it[status] = StatusDonasi.TERSEDIA
                it[dibuatPada] = sekarang
                it[diperbaruiPada] = sekarang
            }
            kabariPenerimaSekitar(id, nama, lokasi, req.radiusKm, sekarang)
        }
        return detail(p, id)
    }

    /** Beri tahu penerima yang sedang butuh pangan dan berada dalam jarak penawaran. */
    private fun kabariPenerimaSekitar(donasiId: UUID, nama: String, lokasi: LokasiDto, radiusKm: Int, sekarang: Instant) {
        Kebutuhan.innerJoin(Lokasi, { userId }, { userId })
            .selectAll().where { Kebutuhan.aktif eq true }
            .map { it[Lokasi.userId] to jarakKm(lokasi.latitude, lokasi.longitude, it[Lokasi.latitude], it[Lokasi.longitude]) }
            .filter { (_, jarak) -> jarak <= radiusKm }
            .sortedBy { (_, jarak) -> jarak }
            .take(50)
            .forEach { (penerima, _) ->
                tambahNotifikasi(penerima, "Ada pangan di dekatmu", "$nama baru saja dibagikan. Lihat dan minta kalau cocok.", sekarang, "donasi:$donasiId")
            }
    }

    fun detail(p: Pengguna, id: UUID): DonasiDto = transaction(db) {
        val r = donasiDenganDonatur().where { Donasi.id eq id }.singleOrNull()
            ?: throw ApiException(404, "Donasi tidak ditemukan")
        val ditarik = r[Donasi.disembunyikan] || r[Donasi.status] == StatusDonasi.DIHAPUS
        if (ditarik && r[Donasi.donaturId] != p.id && !terhubung(p, id)) {
            throw ApiException(404, "Pangan ini sudah tidak tersedia")
        }
        val lokasi = ProfilService.lokasi(p.id)
        keDonasiDto(r, p).let { dto ->
            if (lokasi == null || r[Donasi.donaturId] == p.id) dto
            else dto.copy(jarakKm = jarakKm(lokasi.latitude, lokasi.longitude, dto.latitude, dto.longitude))
        }
    }

    /** Daftar pangan terdekat untuk penerima: yang masih TERSEDIA dan belum lewat batas ambil. */
    fun terdekat(p: Pengguna, lat: Double?, lng: Double?, radiusKm: Double): List<DonasiDto> = transaction(db) {
        val (asalLat, asalLng) = if (lat != null && lng != null) {
            lat to lng
        } else {
            val lokasi = ProfilService.lokasi(p.id) ?: throw ApiException(400, "Isi lokasimu dulu")
            lokasi.latitude to lokasi.longitude
        }
        donasiDenganDonatur()
            .where {
                (Donasi.status eq StatusDonasi.TERSEDIA) and
                    (Donasi.batasAmbil greater clock.instant()) and
                    (Donasi.donaturId neq p.id) and (Donasi.disembunyikan eq false)
            }
            .map { keDonasiDto(it, p) }
            .map { it.copy(jarakKm = jarakKm(asalLat, asalLng, it.latitude, it.longitude)) }
            .filter { it.jarakKm!! <= minOf(radiusKm, it.radiusKm.toDouble()) }
            .sortedBy { it.jarakKm }
            .take(50)
    }

    fun milikSaya(p: Pengguna, status: String?): List<DonasiDto> {
        p.wajibDonatur()
        return transaction(db) {
            donasiDenganDonatur()
                .where { if (status == null) Donasi.donaturId eq p.id else (Donasi.donaturId eq p.id) and (Donasi.status eq status) }
                .orderBy(Donasi.dibuatPada, SortOrder.DESC)
                .map { keDonasiDto(it, p) }
        }
    }

    fun ringkasan(p: Pengguna): RingkasanDonaturDto {
        p.wajibDonatur()
        return transaction(db) {
            val semua = Donasi.selectAll().where { Donasi.donaturId eq p.id }.toList()
            val selesai = semua.filter { it[Donasi.status] == StatusDonasi.SELESAI }
            RingkasanDonaturDto(
                totalBeratGram = selesai.sumOf { it[Donasi.beratGram].toLong() },
                jumlahSelesai = selesai.size.toLong(),
                jumlahAktif = semua.count { it[Donasi.status] in listOf(StatusDonasi.TERSEDIA, StatusDonasi.DIPROSES) }.toLong(),
            )
        }
    }

    fun batalkanDonasi(p: Pengguna, id: UUID): DonasiDto {
        p.wajibDonatur()
        transaction(db) {
            val d = kunciDonasi(id)
            if (d[Donasi.donaturId] != p.id) throw ApiException(403, "Ini bukan donasimu")
            if (d[Donasi.status] !in listOf(StatusDonasi.TERSEDIA, StatusDonasi.DIPROSES)) {
                throw ApiException(409, "Donasi ini sudah tidak bisa dibatalkan")
            }
            val sekarang = clock.instant()
            ubahStatusDonasi(id, StatusDonasi.DIBATALKAN)
            pengajuanAktif(id).forEach {
                ubahStatusPengajuan(it[Pengajuan.id], StatusPengajuan.DIBATALKAN)
                tambahNotifikasi(
                    it[Pengajuan.penerimaId], "Donasi dibatalkan",
                    "${d[Donasi.nama]} dibatalkan oleh donatur.", sekarang, "pengajuan:${it[Pengajuan.id]}",
                )
            }
        }
        return detail(p, id)
    }

    /** Donatur menambah (atau memajukan) waktu ambil. Pangan yang HABIS tampil lagi ke penerima. */
    fun ubahWaktu(p: Pengguna, id: UUID, req: UbahWaktuRequest): DonasiDto {
        p.wajibDonatur()
        val batas = parseWaktu(req.batasAmbil)
        transaction(db) {
            val d = kunciDonasi(id)
            val sekarang = clock.instant()
            if (d[Donasi.donaturId] != p.id) throw ApiException(403, "Ini bukan donasimu")
            if (d[Donasi.status] !in listOf(StatusDonasi.TERSEDIA, StatusDonasi.DIPROSES, StatusDonasi.HABIS)) {
                throw ApiException(409, "Waktu ambilnya sudah tidak bisa diubah")
            }
            if (batas <= sekarang) throw ApiException(400, "Pilih waktu yang belum lewat")
            Donasi.update({ Donasi.id eq id }) {
                it[batasAmbil] = batas
                it[pengingat] = 0
                if (d[Donasi.status] == StatusDonasi.HABIS) it[status] = StatusDonasi.TERSEDIA
                it[diperbaruiPada] = sekarang
            }
            pengajuanAktif(id).forEach {
                tambahNotifikasi(
                    it[Pengajuan.penerimaId], "Waktu ambil berubah",
                    "Donatur mengubah waktu ambil ${d[Donasi.nama]}. Lihat jam barunya.", sekarang, "pengajuan:${it[Pengajuan.id]}",
                )
            }
        }
        return detail(p, id)
    }

    /**
     * Tutup semua yang masih berjalan milik satu akun, waktu akunnya dihapus atau diblokir.
     * Panggil dari dalam transaction. Orang di seberangnya diberi tahu.
     */
    fun hentikanSemua(userId: UUID, sebab: String) {
        val sekarang = clock.instant()
        Donasi.selectAll().where {
            (Donasi.donaturId eq userId) and (Donasi.status inList listOf(StatusDonasi.TERSEDIA, StatusDonasi.DIPROSES))
        }.toList().forEach { tutupDonasi(it, StatusDonasi.DIBATALKAN, sebab) }
        Pengajuan.selectAll().where { (Pengajuan.penerimaId eq userId) and (Pengajuan.status inList StatusPengajuan.AKTIF) }.toList().forEach {
            ubahStatusPengajuan(it[Pengajuan.id], StatusPengajuan.DIBATALKAN)
            if (it[Pengajuan.status] == StatusPengajuan.DISETUJUI) {
                val d = kunciDonasi(it[Pengajuan.donasiId])
                ubahStatusDonasi(d[Donasi.id], StatusDonasi.TERSEDIA)
                tambahNotifikasi(
                    d[Donasi.donaturId], "Permintaan dibatalkan",
                    "Penerima ${d[Donasi.nama]} batal mengambil. Pangan bisa diminta lagi.", sekarang, "donasi:${d[Donasi.id]}",
                )
            }
        }
    }

    /** Pengelola menghapus pangan yang melanggar aturan. Panggil dari dalam transaction. @return alamat fotonya. */
    fun hapusOlehPengelola(id: UUID): String? {
        val d = kunciDonasi(id)
        if (d[Donasi.status] == StatusDonasi.DIHAPUS) throw ApiException(409, "Pangan ini sudah dihapus")
        tutupDonasi(d, StatusDonasi.DIHAPUS, "Pangan ini dihapus karena melanggar aturan SemPat.")
        Donasi.update({ Donasi.id eq id }) {
            it[disembunyikan] = true
            it[fotoUrl] = null
        }
        tambahNotifikasi(
            d[Donasi.donaturId], "Panganmu dihapus pengelola",
            "${d[Donasi.nama]} tidak sesuai aturan SemPat. Kalau ini keliru, tulis lewat Hubungi kami di Profil.",
            clock.instant(), "donasi:$id",
        )
        return d[Donasi.fotoUrl]
    }

    private fun tutupDonasi(d: ResultRow, status: String, sebab: String) {
        ubahStatusDonasi(d[Donasi.id], status)
        pengajuanAktif(d[Donasi.id]).forEach {
            ubahStatusPengajuan(it[Pengajuan.id], StatusPengajuan.DIBATALKAN)
            tambahNotifikasi(
                it[Pengajuan.penerimaId], "Pangan batal dibagikan",
                "${d[Donasi.nama]}: $sebab Coba pangan lain di dekatmu.", clock.instant(), "pengajuan:${it[Pengajuan.id]}",
            )
        }
    }

    // ---------- Pengajuan ----------

    fun ajukan(p: Pengguna, donasiId: UUID, req: AjukanRequest): PengajuanDto {
        p.wajibPenerima()
        val id = UUID.randomUUID()
        transaction(db) {
            val d = kunciDonasi(donasiId)
            val sekarang = clock.instant()
            if (d[Donasi.status] != StatusDonasi.TERSEDIA || d[Donasi.batasAmbil] <= sekarang || d[Donasi.disembunyikan]) {
                throw ApiException(409, "Donasi ini sudah tidak tersedia")
            }
            val sudahAda = Pengajuan.selectAll().where {
                (Pengajuan.donasiId eq donasiId) and (Pengajuan.penerimaId eq p.id) and
                    (Pengajuan.status inList StatusPengajuan.AKTIF)
            }.any()
            if (sudahAda) throw ApiException(409, "Kamu sudah mengajukan donasi ini")
            // Supaya satu orang tidak memborong semua pangan di sekitarnya.
            val berjalan = Pengajuan.selectAll().where { (Pengajuan.penerimaId eq p.id) and (Pengajuan.status inList StatusPengajuan.AKTIF) }.count()
            if (berjalan >= MAKS_PERMINTAAN) {
                throw ApiException(409, "Kamu masih punya $berjalan permintaan berjalan. Selesaikan atau batalkan salah satunya dulu, ya.")
            }

            Pengajuan.insert {
                it[Pengajuan.id] = id
                it[Pengajuan.donasiId] = donasiId
                it[penerimaId] = p.id
                it[catatan] = req.catatan.trim().take(500)
                it[buktiUrl] = req.buktiUrl?.take(500)
                it[status] = StatusPengajuan.MENUNGGU
                it[dibuatPada] = sekarang
                it[diperbaruiPada] = sekarang
            }
            tambahNotifikasi(
                d[Donasi.donaturId], "Ada yang minta panganmu",
                "${Users.selectAll().where { Users.id eq p.id }.single()[Users.nama].rapikanNama()} meminta ${d[Donasi.nama]}. Lihat dan jawab, ya.",
                sekarang, "donasi:$donasiId",
            )
        }
        return pengajuanDto(p, id)
    }

    /** Untuk donatur: siapa saja yang mengajukan donasinya. */
    fun pengajuanUntukDonasi(p: Pengguna, donasiId: UUID): List<PengajuanDto> {
        p.wajibDonatur()
        return transaction(db) {
            val d = Donasi.selectAll().where { Donasi.id eq donasiId }.singleOrNull()
                ?: throw ApiException(404, "Donasi tidak ditemukan")
            if (d[Donasi.donaturId] != p.id) throw ApiException(403, "Ini bukan donasimu")
            pengajuanDenganPenerima()
                .where { Pengajuan.donasiId eq donasiId }
                .orderBy(Pengajuan.dibuatPada, SortOrder.ASC)
                .map { kePengajuanDto(it, kontak = it[Users.noHp]) }
        }
    }

    /** Untuk penerima: semua pengajuannya, lengkap dengan data donasinya. */
    fun pengajuanSaya(p: Pengguna): List<PengajuanDto> {
        p.wajibPenerima()
        return transaction(db) {
            val baris = pengajuanDenganPenerima()
                .where { Pengajuan.penerimaId eq p.id }
                .orderBy(Pengajuan.dibuatPada, SortOrder.DESC)
                .toList()
            val donasi = donasiDenganDonatur()
                .where { Donasi.id inList baris.map { it[Pengajuan.donasiId] }.distinct() }
                .associate { it[Donasi.id] to (keDonasiDto(it, p) to it[Users.noHp]) }
            baris.map {
                val (dto, noHpDonatur) = donasi.getValue(it[Pengajuan.donasiId])
                kePengajuanDto(it, kontak = noHpDonatur).copy(donasi = dto)
            }
        }
    }

    /** Satu permintaan, untuk donatur atau penerima yang terlibat. */
    fun pengajuan(p: Pengguna, id: UUID): PengajuanDto {
        transaction(db) {
            val aju = Pengajuan.selectAll().where { Pengajuan.id eq id }.singleOrNull()
            val donatur = aju?.let { Donasi.selectAll().where { Donasi.id eq it[Pengajuan.donasiId] }.single()[Donasi.donaturId] }
            if (aju == null || (aju[Pengajuan.penerimaId] != p.id && donatur != p.id)) {
                throw ApiException(404, "Permintaan tidak ditemukan")
            }
        }
        return pengajuanDto(p, id)
    }

    fun setujui(p: Pengguna, pengajuanId: UUID): PengajuanDto {
        p.wajibDonatur()
        transaction(db) {
            val (aju, d) = kunciPengajuanDanDonasi(pengajuanId)
            if (d[Donasi.donaturId] != p.id) throw ApiException(403, "Ini bukan donasimu")
            if (aju[Pengajuan.status] != StatusPengajuan.MENUNGGU) throw ApiException(409, "Pengajuan ini sudah diproses")
            if (d[Donasi.status] != StatusDonasi.TERSEDIA) throw ApiException(409, "Donasi ini sudah tidak tersedia")

            val sekarang = clock.instant()
            if (d[Donasi.batasAmbil] <= sekarang) throw ApiException(409, "Waktu ambilnya sudah lewat. Tambah dulu waktunya, lalu setujui.")
            ubahStatusPengajuan(pengajuanId, StatusPengajuan.DISETUJUI)
            ubahStatusDonasi(d[Donasi.id], StatusDonasi.DIPROSES)
            tambahNotifikasi(
                aju[Pengajuan.penerimaId], "Permintaanmu disetujui",
                "${d[Donasi.nama]} siap diambil di ${d[Donasi.alamatAmbil]}.", sekarang, "pengajuan:$pengajuanId",
            )
            // Satu donasi hanya untuk satu penerima: yang lain otomatis ditolak.
            pengajuanAktif(d[Donasi.id]).filter { it[Pengajuan.id] != pengajuanId }.forEach {
                ubahStatusPengajuan(it[Pengajuan.id], StatusPengajuan.DITOLAK)
                tambahNotifikasi(
                    it[Pengajuan.penerimaId], "Permintaan belum berhasil",
                    "${d[Donasi.nama]} sudah diberikan ke penerima lain.", sekarang, "pengajuan:${it[Pengajuan.id]}",
                )
            }
        }
        return pengajuanDto(p, pengajuanId)
    }

    fun tolak(p: Pengguna, pengajuanId: UUID): PengajuanDto {
        p.wajibDonatur()
        transaction(db) {
            val (aju, d) = kunciPengajuanDanDonasi(pengajuanId)
            if (d[Donasi.donaturId] != p.id) throw ApiException(403, "Ini bukan donasimu")
            if (aju[Pengajuan.status] != StatusPengajuan.MENUNGGU) throw ApiException(409, "Pengajuan ini sudah diproses")
            ubahStatusPengajuan(pengajuanId, StatusPengajuan.DITOLAK)
            tambahNotifikasi(
                aju[Pengajuan.penerimaId], "Permintaan belum berhasil",
                "Donatur belum bisa memberikan ${d[Donasi.nama]}. Coba pangan lain di dekatmu.", clock.instant(), "pengajuan:$pengajuanId",
            )
        }
        return pengajuanDto(p, pengajuanId)
    }

    /** Penerima konfirmasi pangan sudah diterima: menutup donasi di sisi donatur. */
    fun konfirmasiDiterima(p: Pengguna, pengajuanId: UUID): PengajuanDto {
        p.wajibPenerima()
        transaction(db) {
            val (aju, d) = kunciPengajuanDanDonasi(pengajuanId)
            if (aju[Pengajuan.penerimaId] != p.id) throw ApiException(403, "Ini bukan pengajuanmu")
            if (aju[Pengajuan.status] != StatusPengajuan.DISETUJUI) {
                throw ApiException(409, "Pengajuan belum disetujui donatur")
            }
            ubahStatusPengajuan(pengajuanId, StatusPengajuan.DITERIMA)
            ubahStatusDonasi(d[Donasi.id], StatusDonasi.SELESAI)
            tambahNotifikasi(
                d[Donasi.donaturId], "Pangan sudah diterima",
                "${d[Donasi.nama]} telah diterima oleh penerima.", clock.instant(), "donasi:${d[Donasi.id]}",
            )
        }
        return pengajuanDto(p, pengajuanId)
    }

    /** Donatur menandai pangan sudah diambil, untuk penerima yang lupa atau tidak terbiasa menekan tombolnya. */
    fun serahkan(p: Pengguna, pengajuanId: UUID): PengajuanDto = tutupPengambilan(p, pengajuanId) { aju, d ->
        ubahStatusPengajuan(pengajuanId, StatusPengajuan.DITERIMA)
        ubahStatusDonasi(d[Donasi.id], StatusDonasi.SELESAI)
        tambahNotifikasi(
            aju[Pengajuan.penerimaId], "Pangan sudah kamu ambil",
            "Donatur menandai ${d[Donasi.nama]} sudah diserahkan kepadamu. Semoga bermanfaat.", clock.instant(), "pengajuan:$pengajuanId",
        )
    }

    /** Penerima yang disetujui tidak datang: pangannya ditawarkan lagi kalau waktunya masih ada. */
    fun tidakDatang(p: Pengguna, pengajuanId: UUID): PengajuanDto = tutupPengambilan(p, pengajuanId) { aju, d ->
        ubahStatusPengajuan(pengajuanId, StatusPengajuan.TIDAK_DATANG)
        ubahStatusDonasi(d[Donasi.id], if (d[Donasi.batasAmbil] > clock.instant()) StatusDonasi.TERSEDIA else StatusDonasi.HABIS)
        tambahNotifikasi(
            aju[Pengajuan.penerimaId], "Pangan tidak jadi diambil",
            "Donatur menandai ${d[Donasi.nama]} tidak kamu ambil. Kalau tidak bisa datang, batalkan lebih awal, ya.", clock.instant(), "pengajuan:$pengajuanId",
        )
    }

    private fun tutupPengambilan(p: Pengguna, pengajuanId: UUID, aksi: (pengajuan: ResultRow, donasi: ResultRow) -> Unit): PengajuanDto {
        p.wajibDonatur()
        transaction(db) {
            val (aju, d) = kunciPengajuanDanDonasi(pengajuanId)
            if (d[Donasi.donaturId] != p.id) throw ApiException(403, "Ini bukan donasimu")
            if (aju[Pengajuan.status] != StatusPengajuan.DISETUJUI) throw ApiException(409, "Permintaan ini sudah selesai atau belum disetujui")
            aksi(aju, d)
        }
        return pengajuanDto(p, pengajuanId)
    }

    fun batalkanPengajuan(p: Pengguna, pengajuanId: UUID): PengajuanDto {
        p.wajibPenerima()
        transaction(db) {
            val (aju, d) = kunciPengajuanDanDonasi(pengajuanId)
            if (aju[Pengajuan.penerimaId] != p.id) throw ApiException(403, "Ini bukan pengajuanmu")
            val status = aju[Pengajuan.status]
            if (status !in StatusPengajuan.AKTIF) throw ApiException(409, "Pengajuan ini sudah tidak bisa dibatalkan")

            ubahStatusPengajuan(pengajuanId, StatusPengajuan.DIBATALKAN)
            if (status == StatusPengajuan.DISETUJUI && d[Donasi.status] == StatusDonasi.DIPROSES) {
                ubahStatusDonasi(d[Donasi.id], StatusDonasi.TERSEDIA)
                tambahNotifikasi(
                    d[Donasi.donaturId], "Permintaan dibatalkan",
                    "Penerima membatalkan ${d[Donasi.nama]}. Pangan bisa diminta lagi.", clock.instant(), "donasi:${d[Donasi.id]}",
                )
            }
        }
        return pengajuanDto(p, pengajuanId)
    }

    // ---------- Bantuan internal (dipanggil di dalam transaction) ----------

    private fun donasiDenganDonatur() =
        Donasi.join(Users, org.jetbrains.exposed.sql.JoinType.INNER, Donasi.donaturId, Users.id).selectAll()

    private fun pengajuanDenganPenerima() =
        Pengajuan.join(Users, org.jetbrains.exposed.sql.JoinType.INNER, Pengajuan.penerimaId, Users.id).selectAll()

    /** SELECT ... FOR UPDATE: dua donatur/penerima yang menekan tombol bersamaan tidak saling tabrak. */
    private fun kunciDonasi(id: UUID): ResultRow =
        Donasi.selectAll().where { Donasi.id eq id }.forUpdate().singleOrNull()
            ?: throw ApiException(404, "Donasi tidak ditemukan")

    private fun kunciPengajuanDanDonasi(pengajuanId: UUID): Pair<ResultRow, ResultRow> {
        val aju = Pengajuan.selectAll().where { Pengajuan.id eq pengajuanId }.singleOrNull()
            ?: throw ApiException(404, "Pengajuan tidak ditemukan")
        // Kunci donasinya dulu, baru baca ulang pengajuan supaya statusnya pasti terbaru.
        val d = kunciDonasi(aju[Pengajuan.donasiId])
        val terbaru = Pengajuan.selectAll().where { Pengajuan.id eq pengajuanId }.forUpdate().single()
        return terbaru to d
    }

    private fun pengajuanAktif(donasiId: UUID) = Pengajuan.selectAll().where {
        (Pengajuan.donasiId eq donasiId) and (Pengajuan.status inList StatusPengajuan.AKTIF)
    }.toList()

    private fun ubahStatusDonasi(id: UUID, status: String) {
        Donasi.update({ Donasi.id eq id }) {
            it[Donasi.status] = status
            it[diperbaruiPada] = clock.instant()
        }
    }

    private fun ubahStatusPengajuan(id: UUID, status: String) {
        Pengajuan.update({ Pengajuan.id eq id }) {
            it[Pengajuan.status] = status
            it[diperbaruiPada] = clock.instant()
        }
    }

    /** Pengajuan dilihat dari sisi [p]: kontak = nomor pihak lain, hanya kalau sudah disetujui. */
    private fun pengajuanDto(p: Pengguna, id: UUID): PengajuanDto = transaction(db) {
        val aju = pengajuanDenganPenerima().where { Pengajuan.id eq id }.single()
        val kontak = if (p.donatur) {
            aju[Users.noHp]
        } else {
            donasiDenganDonatur().where { Donasi.id eq aju[Pengajuan.donasiId] }.single()[Users.noHp]
        }
        val donasi = donasiDenganDonatur().where { Donasi.id eq aju[Pengajuan.donasiId] }.single()
        kePengajuanDto(aju, kontak).copy(donasi = keDonasiDto(donasi, p))
    }

    private fun kePengajuanDto(r: ResultRow, kontak: String?): PengajuanDto {
        val status = r[Pengajuan.status]
        val donasi = Donasi.selectAll().where { Donasi.id eq r[Pengajuan.donasiId] }.single()
        val lokasi = ProfilService.lokasi(r[Pengajuan.penerimaId])
        val kebutuhan = Kebutuhan.selectAll().where { Kebutuhan.userId eq r[Pengajuan.penerimaId] }.singleOrNull()
        return PengajuanDto(
            id = r[Pengajuan.id].toString(),
            donasiId = r[Pengajuan.donasiId].toString(),
            penerimaId = r[Pengajuan.penerimaId].toString(),
            namaPenerima = r[Users.nama].rapikanNama(),
            catatan = r[Pengajuan.catatan],
            buktiUrl = r[Pengajuan.buktiUrl],
            status = status,
            // Nomor akun yang sudah dihapus diganti huruf "x…" (ProfilService.hapusAkun).
            noHpKontak = kontak?.takeIf { status in StatusPengajuan.TERHUBUNG && !it.startsWith("x") },
            dibuatPada = r[Pengajuan.dibuatPada].toString(),
            diperbaruiPada = r[Pengajuan.diperbaruiPada].toString(),
            fotoPenerima = r[Users.fotoProfil],
            ktpTerisi = r[Users.nikHash] != null,
            jarakKm = lokasi?.let {
                val (lat, lng) = titikSamar(r[Pengajuan.penerimaId], it.latitude, it.longitude)
                jarakKm(donasi[Donasi.latitude], donasi[Donasi.longitude], lat, lng)
            },
            wilayahPenerima = lokasi?.let { wilayahDari(it.alamat, r[Users.kabupatenKota]) }.orEmpty(),
            jumlahOrang = kebutuhan?.get(Kebutuhan.jumlahOrang),
        )
    }

    private fun terhubung(p: Pengguna, donasiId: UUID) = Pengajuan.selectAll().where {
        (Pengajuan.donasiId eq donasiId) and (Pengajuan.penerimaId eq p.id) and (Pengajuan.status inList StatusPengajuan.TERHUBUNG)
    }.any()

    /** Donasi dilihat dari sisi [p]: alamat tepat hanya untuk pemilik dan penerima yang sudah disetujui. */
    private fun keDonasiDto(r: ResultRow, p: Pengguna): DonasiDto {
        val milikSendiri = r[Donasi.donaturId] == p.id
        val tepat = milikSendiri || terhubung(p, r[Donasi.id])
        val dto = keDonasiDto(r)
        if (!tepat) {
            val (lat, lng) = titikSamar(r[Donasi.donaturId], dto.latitude, dto.longitude)
            return dto.copy(
                latitude = lat,
                longitude = lng,
                alamatAmbil = wilayahDari(dto.alamatAmbil, r[Users.kabupatenKota]),
                lokasiTepat = false,
            )
        }
        val menunggu = if (!milikSendiri) 0 else Pengajuan.selectAll().where {
            (Pengajuan.donasiId eq r[Donasi.id]) and (Pengajuan.status eq StatusPengajuan.MENUNGGU)
        }.count().toInt()
        return dto.copy(
            permintaanMenunggu = menunggu,
            // Donasi lama belum menyimpan patokan; pakai yang di profil hanya kalau tempatnya sama.
            patokan = r[Donasi.patokan].ifBlank {
                ProfilService.lokasi(r[Donasi.donaturId])?.takeIf { it.alamat == r[Donasi.alamatAmbil] }?.patokan.orEmpty()
            },
            disembunyikan = r[Donasi.disembunyikan],
        )
    }

    private fun keDonasiDto(r: ResultRow) = DonasiDto(
        id = r[Donasi.id].toString(),
        donaturId = r[Donasi.donaturId].toString(),
        namaDonatur = r[Users.nama].rapikanNama(),
        nama = r[Donasi.nama],
        kategori = r[Donasi.kategori],
        jumlah = r[Donasi.jumlah],
        beratGram = r[Donasi.beratGram],
        catatan = r[Donasi.catatan],
        fotoUrl = r[Donasi.fotoUrl],
        alamatAmbil = r[Donasi.alamatAmbil],
        latitude = r[Donasi.latitude],
        longitude = r[Donasi.longitude],
        batasAmbil = r[Donasi.batasAmbil].toString(),
        status = r[Donasi.status],
        dibuatPada = r[Donasi.dibuatPada].toString(),
        fotoDonatur = r[Users.fotoProfil],
        radiusKm = r[Donasi.radiusKm],
    )

    companion object {
        val STATUS_DONASI = setOf(StatusDonasi.TERSEDIA, StatusDonasi.DIPROSES, StatusDonasi.SELESAI, StatusDonasi.DIBATALKAN, StatusDonasi.HABIS, StatusDonasi.DIHAPUS)
        const val MAKS_PERMINTAAN = 5

        fun parseWaktu(input: String): Instant = try {
            OffsetDateTime.parse(input).toInstant()
        } catch (_: DateTimeParseException) {
            throw ApiException(400, "Format waktu harus ISO-8601, mis. 2026-11-22T17:00:00+07:00")
        }

        /** Jarak garis lurus (haversine), dibulatkan 1 angka di belakang koma. */
        fun jarakKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLng = Math.toRadians(lng2 - lng1)
            val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
            return round(2 * 6371.0 * asin(sqrt(a)) * 10) / 10
        }
    }
}
