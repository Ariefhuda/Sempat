package com.sempatapps.server.auth

import java.time.temporal.ChronoUnit
import com.sempatapps.server.keamanan.PembatasCoba
import com.sempatapps.server.db.Perangkat
import com.sempatapps.server.db.StatusAkun
import com.sempatapps.server.db.KodeOtp
import com.sempatapps.server.db.Lokasi
import com.sempatapps.server.db.Users
import org.jetbrains.exposed.exceptions.ExposedSQLException
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.upsert
import org.mindrot.jbcrypt.BCrypt
import org.slf4j.LoggerFactory
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class AuthService(
    private val db: Database,
    private val tokens: TokenService,
    nikSecret: String,
    private val otpDevMode: Boolean,
    /** Pengirim WhatsApp (mis. Fonnte::kirim). null = belum dipasang, kode cuma muncul di log. */
    private val kirimWhatsApp: ((noHp: String, pesan: String) -> Boolean)? = null,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val log = LoggerFactory.getLogger(AuthService::class.java)
    private val random = SecureRandom()
    private val nikKey = SecretKeySpec(nikSecret.toByteArray(), "HmacSHA256")

    /** Kode untuk daftar: nomor HP belum boleh terdaftar. */
    fun kirimOtp(request: KirimOtpRequest): KirimOtpResponse {
        val noHp = normalisasiNoHp(request.noHp)
        if (sudahTerdaftar(noHp)) throw ApiException(409, "Nomor HP sudah terdaftar. Silakan masuk.")
        return buatDanKirimKode(noHp)
    }

    fun cekOtp(request: CekOtpRequest): CekOtpResponse {
        val noHp = normalisasiNoHp(request.noHp)
        cocokkanKode(noHp, request.kode)
        return CekOtpResponse(tokens.buatTokenVerifikasi(noHp))
    }

    /** Kode untuk masuk (kalau lupa password): kebalikan daftar, nomor HP harus sudah terdaftar. */
    fun kirimOtpMasuk(request: KirimOtpRequest): KirimOtpResponse {
        val noHp = normalisasiNoHp(request.noHp)
        if (!sudahTerdaftar(noHp)) throw ApiException(404, "Nomor HP belum terdaftar. Daftar dulu, ya.")
        // Akun contoh memakai nomor yang tidak ada orangnya, jadi tidak ada yang bisa menerima kodenya.
        if (akunContoh(noHp)) throw ApiException(403, "Akun contoh hanya bisa masuk dengan password.")
        // Kode masuk TIDAK pernah ikut di balasan, walau mode uji: kalau ikut, siapa pun yang tahu
        // nomor HP seseorang bisa masuk ke akunnya.
        return buatDanKirimKode(noHp).copy(kodeDev = null)
    }

    fun masukPakaiOtp(request: CekOtpRequest): SesiResponse {
        val noHp = normalisasiNoHp(request.noHp)
        cocokkanKode(noHp, request.kode)
        val baris = transaction(db) { Users.selectAll().where { Users.noHp eq noHp }.single() }
        return sesiUntuk(baris)
    }

    private fun sudahTerdaftar(noHp: String): Boolean =
        transaction(db) { Users.selectAll().where { Users.noHp eq noHp }.any() }

    private fun akunContoh(noHp: String): Boolean =
        transaction(db) { Users.selectAll().where { (Users.noHp eq noHp) and (Users.contoh eq true) }.any() }

    private val kirimanPerNomor = ConcurrentHashMap<String, List<Instant>>()

    /** Maksimal [MAKS_KIRIM_PER_JAM] kode per nomor per jam: menahan tebak-tebakan kode dan tagihan WhatsApp. */
    private fun cekBatasKirim(noHp: String) {
        val batas = clock.instant() - Duration.ofHours(1)
        kirimanPerNomor.entries.removeIf { (_, waktu) -> waktu.all { it < batas } }
        val baru = kirimanPerNomor.compute(noHp) { _, lama -> lama.orEmpty().filter { it >= batas } + clock.instant() }
        if (baru!!.size > MAKS_KIRIM_PER_JAM) throw ApiException(429, "Terlalu sering minta kode. Coba lagi 1 jam lagi.")
    }

    /** Buat kode 6 angka, simpan hash-nya, lalu kirim ke WhatsApp (atau log kalau WhatsApp belum dipasang). */
    private fun buatDanKirimKode(noHp: String): KirimOtpResponse {
        val sekarang = clock.instant()
        val kode = transaction(db) {
            val terakhir = KodeOtp.selectAll().where { KodeOtp.noHp eq noHp }.singleOrNull()
            if (terakhir != null && terakhir[KodeOtp.dikirimPada] + JEDA_KIRIM_ULANG > sekarang) {
                throw ApiException(429, "Tunggu sebentar sebelum kirim ulang kode")
            }

            cekBatasKirim(noHp)
            val kode = (0 until 6).joinToString("") { random.nextInt(10).toString() }
            KodeOtp.upsert {
                it[KodeOtp.noHp] = noHp
                it[kodeHash] = BCrypt.hashpw(kode, BCrypt.gensalt())
                it[berlakuSampai] = sekarang + UMUR_KODE
                it[dikirimPada] = sekarang
                it[salahCoba] = 0
            }
            kode
        }

        if (kirimWhatsApp == null) {
            // Kode hanya dicetak di mode uji, supaya log server sungguhan tidak berisi kode.
            if (!otpDevMode) throw ApiException(503, "Pengiriman kode WhatsApp belum aktif. Coba lagi nanti.")
            log.info("Kode OTP untuk {}: {}", noHp, kode)
        } else {
            val pesan = "Kode verifikasi SEMPAT kamu: $kode\n\n" +
                "Berlaku ${UMUR_KODE.toMinutes()} menit. Jangan berikan kode ini ke siapa pun."
            if (!kirimWhatsApp.invoke(noHp, pesan)) {
                // Hapus kodenya supaya pengguna bisa langsung coba lagi tanpa menunggu 60 detik.
                transaction(db) { KodeOtp.deleteWhere { KodeOtp.noHp eq noHp } }
                throw ApiException(502, "Kode gagal dikirim ke WhatsApp. Coba lagi sebentar lagi.")
            }
        }

        return KirimOtpResponse(
            berlakuDetik = UMUR_KODE.seconds.toInt(),
            kirimUlangDetik = JEDA_KIRIM_ULANG.seconds.toInt(),
            kodeDev = kode.takeIf { otpDevMode && kirimWhatsApp == null },
        )
    }

    /** Lempar ApiException kalau kodenya salah/kedaluwarsa. Kode yang benar langsung dihapus (sekali pakai). */
    private fun cocokkanKode(noHp: String, kode: String) {
        val cocok = transaction(db) {
            val baris = KodeOtp.selectAll().where { KodeOtp.noHp eq noHp }.singleOrNull()
                ?: throw ApiException(400, "Kode belum dikirim. Minta kode dulu.")
            if (baris[KodeOtp.salahCoba] >= MAKS_SALAH) {
                throw ApiException(429, "Terlalu banyak salah. Kirim ulang kode.")
            }
            if (baris[KodeOtp.berlakuSampai] < clock.instant()) {
                throw ApiException(400, "Kode sudah kedaluwarsa. Kirim ulang kode.")
            }
            val cocok = BCrypt.checkpw(kode, baris[KodeOtp.kodeHash])
            if (cocok) {
                KodeOtp.deleteWhere { KodeOtp.noHp eq noHp }
            } else {
                KodeOtp.update({ KodeOtp.noHp eq noHp }) { it[salahCoba] = baris[KodeOtp.salahCoba] + 1 }
            }
            cocok
        }
        if (!cocok) throw ApiException(400, "Kode salah")
    }

    fun daftar(request: DaftarRequest): SesiResponse {
        val noHp = tokens.cekTokenVerifikasi(request.tokenVerifikasi)
            ?: throw ApiException(401, "Verifikasi nomor HP sudah kedaluwarsa. Ulangi kirim kode.")
        if (request.peran !in PERAN) throw ApiException(400, "Peran tidak dikenal")
        val nik = request.nik.takeIf { it.isNotBlank() }?.let(::validasiNik)
        val nama = request.nama.trim().ifEmpty { throw ApiException(400, "Nama wajib diisi") }
        val kota = request.kabupatenKota.trim().ifEmpty { throw ApiException(400, "Kota wajib diisi") }
        val tanggalLahir = request.tanggalLahir.takeIf { it.isNotBlank() }?.let(::parseTanggalLahir)
        validasiPassword(request.password)
        val lokasi = request.lokasi
        if (lokasi.latitude !in -90.0..90.0 || lokasi.longitude !in -180.0..180.0) {
            throw ApiException(400, "Lokasi tidak valid")
        }

        val nikHash = nik?.let(::hashNik)
        val id = UUID.randomUUID()
        try {
            transaction(db) {
                if (nikHash != null && Users.selectAll().where { Users.nikHash eq nikHash }.any()) {
                    throw ApiException(409, "NIK ini sudah terdaftar")
                }
                if (Users.selectAll().where { Users.noHp eq noHp }.any()) {
                    throw ApiException(409, "Nomor HP sudah terdaftar. Silakan masuk.")
                }
                Users.insert {
                    it[Users.id] = id
                    it[peran] = request.peran
                    it[Users.noHp] = noHp
                    it[Users.nikHash] = nikHash
                    it[nikTampil] = nik?.let(::samarkanNik)
                    it[Users.nama] = nama
                    it[Users.tanggalLahir] = tanggalLahir
                    it[kabupatenKota] = kota
                    it[passwordHash] = BCrypt.hashpw(request.password, BCrypt.gensalt())
                    it[dibuatPada] = clock.instant()
                }
                Lokasi.insert {
                    it[userId] = id
                    it[latitude] = lokasi.latitude
                    it[longitude] = lokasi.longitude
                    it[alamat] = lokasi.alamat.take(255)
                    it[patokan] = lokasi.patokan.take(255)
                }
            }
        } catch (e: ExposedSQLException) {
            // Dua request daftar bersamaan dengan data sama: yang kalah kena unique index.
            log.warn("Gagal simpan user baru", e)
            throw ApiException(409, "NIK atau nomor HP sudah terdaftar")
        }

        return SesiResponse(
            token = tokens.buatTokenSesi(id, request.peran),
            user = UserDto(id = id.toString(), peran = request.peran, nama = nama, noHp = noHp),
        )
    }

    fun masuk(request: MasukRequest): SesiResponse {
        val noHp = runCatching { normalisasiNoHp(request.noHp) }.getOrNull()
            ?: throw ApiException(401, SALAH_MASUK)
        pembatas.periksa(noHp)
        val baris = transaction(db) { Users.selectAll().where { Users.noHp eq noHp }.singleOrNull() }
        // Tetap jalankan bcrypt walau user tidak ada, supaya waktu respons tidak membocorkan nomor terdaftar.
        val hash = baris?.get(Users.passwordHash) ?: HASH_PALSU
        if (!BCrypt.checkpw(request.password, hash) || baris == null) {
            pembatas.catatSalah(noHp)
            throw ApiException(401, SALAH_MASUK)
        }
        pembatas.berhasil(noHp)

        return sesiUntuk(baris)
    }

    /** Pesan kenapa token sesi ini tidak berlaku lagi, atau null kalau masih berlaku. */
    fun sebabDitolak(id: UUID, tokenDibuat: Instant?): String? {
        val u = transaction(db) { Users.selectAll().where { Users.id eq id }.singleOrNull() }
        val sejak = u?.get(Users.sesiSejak)
        return when {
            u == null || u[Users.status] == StatusAkun.DIHAPUS -> "Akun tidak ditemukan. Silakan masuk lagi."
            u[Users.status] == StatusAkun.DIBLOKIR -> DIBLOKIR
            sejak != null && (tokenDibuat == null || tokenDibuat < sejak) -> "Password akun ini baru diganti. Silakan masuk lagi."
            else -> null
        }
    }

    /** Ganti password. HP lain yang masih masuk ikut dikeluarkan; HP ini dapat token baru. */
    fun gantiPassword(userId: UUID, request: GantiPasswordRequest): SesiResponse {
        val u = akunSungguhan(userId)
        validasiPassword(request.passwordBaru)
        val kode = request.kode
        if (kode != null) cocokkanKode(u[Users.noHp], kode) else wajibPasswordBenar(u, request.passwordLama.orEmpty())
        val baris = transaction(db) {
            Users.update({ Users.id eq userId }) {
                it[passwordHash] = BCrypt.hashpw(request.passwordBaru, BCrypt.gensalt())
                // Waktu di token hanya sampai detik, jadi dibulatkan supaya token baru di bawah tidak ikut tertolak.
                it[sesiSejak] = Instant.now().truncatedTo(ChronoUnit.SECONDS)
            }
            Perangkat.deleteWhere { Perangkat.userId eq userId }
            Users.selectAll().where { Users.id eq userId }.single()
        }
        return sesiUntuk(baris)
    }

    /** Password dicek ulang sebelum akun dihapus, supaya HP yang tertinggal tidak bisa dipakai menghapusnya. */
    fun pastikanBolehHapus(userId: UUID, password: String) = wajibPasswordBenar(akunSungguhan(userId), password)

    private fun akunSungguhan(userId: UUID): ResultRow {
        val u = transaction(db) { Users.selectAll().where { Users.id eq userId }.single() }
        if (u[Users.contoh]) throw ApiException(403, "Ini akun contoh, jadi bagian ini tidak bisa diubah.")
        return u
    }

    private fun wajibPasswordBenar(u: ResultRow, password: String) {
        val kunci = "akun:${u[Users.id]}"
        pembatas.periksa(kunci)
        // 400, bukan 401: 401 membuat app mengira sesinya berakhir.
        if (!BCrypt.checkpw(password, u[Users.passwordHash])) {
            pembatas.catatSalah(kunci)
            throw ApiException(400, "Password yang sekarang salah")
        }
        pembatas.berhasil(kunci)
    }

    private val pembatas = PembatasCoba(maks = 10, clock = clock)

    private fun sesiUntuk(baris: ResultRow): SesiResponse {
        if (baris[Users.status] == StatusAkun.DIBLOKIR) throw ApiException(403, DIBLOKIR)
        val id = baris[Users.id]
        return SesiResponse(
            token = tokens.buatTokenSesi(id, baris[Users.peran]),
            user = UserDto(id = id.toString(), peran = baris[Users.peran], nama = baris[Users.nama], noHp = baris[Users.noHp]),
        )
    }

    private fun hashNik(nik: String): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(nikKey) }
        return mac.doFinal(nik.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    companion object {
        val PERAN = setOf("DONOR", "RECIPIENT")
        private val UMUR_KODE = Duration.ofMinutes(5)
        private val JEDA_KIRIM_ULANG = Duration.ofSeconds(60)
        private const val MAKS_SALAH = 5
        private const val MAKS_KIRIM_PER_JAM = 6
        const val DIBLOKIR = "Akun ini dihentikan pengelola karena melanggar aturan SemPat."
        private const val SALAH_MASUK = "Nomor HP atau password salah"
        private val HASH_PALSU = BCrypt.hashpw("tidak-dipakai", BCrypt.gensalt())
    }
}
