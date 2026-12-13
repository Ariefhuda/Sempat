package com.sempatapps.server.keamanan

import com.sempatapps.server.auth.AUTH_ADMIN
import com.sempatapps.server.auth.ApiException
import com.sempatapps.server.auth.TokenService
import com.sempatapps.server.db.Donasi
import com.sempatapps.server.db.JenisLaporan
import com.sempatapps.server.db.Kebutuhan
import com.sempatapps.server.db.Laporan
import com.sempatapps.server.db.Perangkat
import com.sempatapps.server.db.StatusAkun
import com.sempatapps.server.db.StatusDonasi
import com.sempatapps.server.db.Users
import com.sempatapps.server.donasi.DonasiService
import com.sempatapps.server.foto.FotoService
import com.sempatapps.server.idParam
import com.sempatapps.server.notifikasi.tambahNotifikasi
import com.sempatapps.server.sekitar.rapikanNama
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.JoinType
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.security.MessageDigest
import java.time.Clock
import java.util.UUID

@Serializable
data class MasukAdminRequest(val password: String)

@Serializable
data class TokenAdmin(val token: String)

@Serializable
data class RingkasanAdmin(val laporanBaru: Long, val disembunyikan: Long, val panganTersedia: Long, val pengguna: Long, val diblokir: Long)

@Serializable
data class LaporanAdmin(
    val id: String,
    /** PANGAN | ORANG | BANTUAN */
    val jenis: String,
    val alasan: String,
    val keterangan: String,
    val dibuatPada: String,
    val pelapor: String,
    /** Hanya untuk BANTUAN, supaya pengelola bisa membalas. */
    val noHpPelapor: String? = null,
    val pangan: PanganAdmin? = null,
    val terlapor: PenggunaAdmin? = null,
)

@Serializable
data class PanganAdmin(
    val id: String,
    val nama: String,
    val jumlah: String,
    val catatan: String,
    val fotoUrl: String?,
    val status: String,
    val disembunyikan: Boolean,
    val jumlahLaporan: Long,
    val donaturId: String,
    val namaDonatur: String,
    val dibuatPada: String,
)

@Serializable
data class PenggunaAdmin(val id: String, val nama: String, val peran: String, val kota: String, val noHp: String, val status: String, val contoh: Boolean)

/** Pekerjaan pengelola: memeriksa laporan, menarik pangan yang tidak pantas, dan memblokir akun. */
class AdminService(
    private val db: Database,
    private val tokens: TokenService,
    private val donasi: DonasiService,
    private val foto: FotoService,
    private val password: String,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val pembatas = PembatasCoba(maks = 8, clock = clock)

    init {
        require(password.length >= 10) { "ADMIN_PASSWORD minimal 10 huruf atau angka" }
    }

    fun masuk(coba: String): TokenAdmin {
        pembatas.periksa(KUNCI)
        // isEqual membandingkan dalam waktu yang sama, berapa pun huruf depannya yang cocok.
        if (!MessageDigest.isEqual(coba.toByteArray(), password.toByteArray())) {
            pembatas.catatSalah(KUNCI)
            throw ApiException(401, "Password pengelola salah")
        }
        pembatas.berhasil(KUNCI)
        return TokenAdmin(tokens.buatTokenAdmin())
    }

    fun ringkasan(): RingkasanAdmin = transaction(db) {
        RingkasanAdmin(
            laporanBaru = Laporan.selectAll().where { Laporan.selesai eq false }.count(),
            disembunyikan = Donasi.selectAll().where { (Donasi.disembunyikan eq true) and (Donasi.status neq StatusDonasi.DIHAPUS) }.count(),
            panganTersedia = Donasi.selectAll().where { Donasi.status eq StatusDonasi.TERSEDIA }.count(),
            pengguna = Users.selectAll().where { Users.status eq StatusAkun.AKTIF }.count(),
            diblokir = Users.selectAll().where { Users.status eq StatusAkun.DIBLOKIR }.count(),
        )
    }

    fun laporan(selesai: Boolean): List<LaporanAdmin> = transaction(db) {
        Laporan.selectAll().where { Laporan.selesai eq selesai }.orderBy(Laporan.dibuatPada, SortOrder.DESC).limit(200).map { r ->
            val pelapor = Users.selectAll().where { Users.id eq r[Laporan.pelaporId] }.single()
            LaporanAdmin(
                id = r[Laporan.id].toString(),
                jenis = r[Laporan.jenis],
                alasan = r[Laporan.alasan],
                keterangan = r[Laporan.keterangan],
                dibuatPada = r[Laporan.dibuatPada].toString(),
                pelapor = pelapor[Users.nama].rapikanNama(),
                noHpPelapor = pelapor[Users.noHp].takeIf { r[Laporan.jenis] == JenisLaporan.BANTUAN && !it.startsWith("x") },
                pangan = r[Laporan.donasiId]?.let { id -> panganDenganDonatur().where { Donasi.id eq id }.single().let(::kePangan) },
                terlapor = r[Laporan.terlaporId]?.let { id -> Users.selectAll().where { Users.id eq id }.single().let(::kePengguna) },
            )
        }
    }

    fun pangan(cari: String): List<PanganAdmin> = transaction(db) {
        val pola = "%${bersihkanPola(cari)}%"
        panganDenganDonatur()
            .where { (Donasi.nama.lowerCase() like pola) and (Donasi.status neq StatusDonasi.DIHAPUS) }
            .orderBy(Donasi.dibuatPada, SortOrder.DESC).limit(100).map(::kePangan)
    }

    fun pengguna(cari: String): List<PenggunaAdmin> = transaction(db) {
        val pola = "%${bersihkanPola(cari)}%"
        Users.selectAll()
            .where { (Users.nama.lowerCase() like pola) and (Users.status neq StatusAkun.DIHAPUS) }
            .orderBy(Users.dibuatPada, SortOrder.DESC).limit(100).map(::kePengguna)
    }

    fun sembunyikan(id: UUID) = transaction(db) {
        wajibAda(id)
        Donasi.update({ Donasi.id eq id }) { it[disembunyikan] = true }
        Unit
    }

    /** Pangan ternyata baik-baik saja: tampil lagi, dan laporannya ditutup supaya hitungannya mulai dari nol. */
    fun pulihkan(id: UUID) = transaction(db) {
        val d = wajibAda(id)
        if (d[Donasi.status] == StatusDonasi.DIHAPUS) throw ApiException(409, "Pangan yang sudah dihapus tidak bisa ditampilkan lagi")
        Donasi.update({ Donasi.id eq id }) { it[disembunyikan] = false }
        tutupLaporanPangan(id)
        if (d[Donasi.disembunyikan]) {
            tambahNotifikasi(
                d[Donasi.donaturId], "Panganmu tampil lagi", "${d[Donasi.nama]} sudah diperiksa dan tidak ada masalah. Maaf mengganggu.",
                clock.instant(), "donasi:$id",
            )
        }
    }

    fun hapusPangan(id: UUID) {
        val alamatFoto = transaction(db) {
            donasi.hapusOlehPengelola(id).also { tutupLaporanPangan(id) }
        }
        foto.hapus(alamatFoto)
    }

    /** Akun yang diblokir langsung keluar dari semua HP dan tidak bisa masuk lagi. Semua yang berjalan dibatalkan. */
    fun blokir(id: UUID) = transaction(db) {
        val u = Users.selectAll().where { Users.id eq id }.singleOrNull() ?: throw ApiException(404, "Pengguna tidak ditemukan")
        if (u[Users.status] != StatusAkun.AKTIF) throw ApiException(409, "Akun ini sudah tidak aktif")
        donasi.hentikanSemua(id, "Dibatalkan oleh pengelola.")
        Kebutuhan.update({ Kebutuhan.userId eq id }) { it[aktif] = false }
        Perangkat.deleteWhere { userId eq id }
        Users.update({ Users.id eq id }) { it[status] = StatusAkun.DIBLOKIR }
        Laporan.update({ (Laporan.terlaporId eq id) and (Laporan.jenis eq JenisLaporan.ORANG) }) { it[selesai] = true }
        Unit
    }

    fun bukaBlokir(id: UUID) = transaction(db) {
        val berubah = Users.update({ (Users.id eq id) and (Users.status eq StatusAkun.DIBLOKIR) }) { it[status] = StatusAkun.AKTIF }
        if (berubah == 0) throw ApiException(409, "Akun ini tidak sedang diblokir")
    }

    fun selesaikanLaporan(id: UUID) = transaction(db) {
        if (Laporan.update({ Laporan.id eq id }) { it[selesai] = true } == 0) throw ApiException(404, "Laporan tidak ditemukan")
    }

    private fun wajibAda(id: UUID) = Donasi.selectAll().where { Donasi.id eq id }.forUpdate().singleOrNull()
        ?: throw ApiException(404, "Pangan tidak ditemukan")

    private fun tutupLaporanPangan(id: UUID) {
        Laporan.update({ (Laporan.donasiId eq id) and (Laporan.jenis eq JenisLaporan.PANGAN) }) { it[selesai] = true }
    }

    private fun panganDenganDonatur() = Donasi.join(Users, JoinType.INNER, Donasi.donaturId, Users.id).selectAll()

    private fun bersihkanPola(cari: String) = cari.trim().lowercase().filter { it != '%' && it != '_' && it != '\\' }.take(50)

    private fun kePangan(r: ResultRow) = PanganAdmin(
        id = r[Donasi.id].toString(),
        nama = r[Donasi.nama],
        jumlah = r[Donasi.jumlah],
        catatan = r[Donasi.catatan],
        fotoUrl = r[Donasi.fotoUrl],
        status = r[Donasi.status],
        disembunyikan = r[Donasi.disembunyikan],
        jumlahLaporan = Laporan.selectAll().where {
            (Laporan.donasiId eq r[Donasi.id]) and (Laporan.jenis eq JenisLaporan.PANGAN) and (Laporan.selesai eq false)
        }.count(),
        donaturId = r[Donasi.donaturId].toString(),
        namaDonatur = r[Users.nama].rapikanNama(),
        dibuatPada = r[Donasi.dibuatPada].toString(),
    )

    private fun kePengguna(r: ResultRow) = PenggunaAdmin(
        id = r[Users.id].toString(),
        nama = r[Users.nama].rapikanNama(),
        peran = r[Users.peran],
        kota = r[Users.kabupatenKota].rapikanNama(),
        // Nomor disamarkan: pengelola cukup mengenali akunnya, tidak perlu nomor lengkap semua orang.
        noHp = r[Users.noHp].let { if (it.startsWith("x")) "-" else it.take(4) + "••••" + it.takeLast(3) },
        status = r[Users.status],
        contoh = r[Users.contoh],
    )

    private companion object {
        const val KUNCI = "admin"
    }
}

/** Halaman pengelola di /admin dan datanya di /admin/api. Dipasang hanya kalau ADMIN_PASSWORD diisi. */
fun Route.rutePengelola(admin: AdminService) {
    val halaman = AdminService::class.java.getResource("/admin.html")!!.readText()
    get("/admin") {
        // Halaman ini hanya boleh menjalankan kodenya sendiri, dan tidak boleh ditempel di situs lain.
        call.response.header(
            "Content-Security-Policy",
            "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src 'self'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'",
        )
        call.response.header(HttpHeaders.CacheControl, "no-store")
        call.respondText(halaman, ContentType.Text.Html)
    }
    route("/admin/api") {
        post("/masuk") { call.respond(admin.masuk(call.receive<MasukAdminRequest>().password)) }
        authenticate(AUTH_ADMIN) {
            get("/ringkasan") { call.respond(admin.ringkasan()) }
            get("/laporan") { call.respond(admin.laporan(call.request.queryParameters["selesai"] == "true")) }
            get("/pangan") { call.respond(admin.pangan(call.request.queryParameters["cari"].orEmpty())) }
            get("/pengguna") { call.respond(admin.pengguna(call.request.queryParameters["cari"].orEmpty())) }
            aksi("/laporan/{id}/selesai", admin::selesaikanLaporan)
            aksi("/pangan/{id}/sembunyikan", admin::sembunyikan)
            aksi("/pangan/{id}/pulihkan", admin::pulihkan)
            aksi("/pangan/{id}/hapus", admin::hapusPangan)
            aksi("/pengguna/{id}/blokir", admin::blokir)
            aksi("/pengguna/{id}/buka", admin::bukaBlokir)
        }
    }
}

private fun Route.aksi(path: String, kerjakan: (UUID) -> Unit) {
    post(path) {
        kerjakan(call.idParam())
        call.respond(HttpStatusCode.NoContent)
    }
}
