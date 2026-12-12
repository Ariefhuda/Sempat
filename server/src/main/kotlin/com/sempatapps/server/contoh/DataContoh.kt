package com.sempatapps.server.contoh

import com.sempatapps.server.db.Donasi
import com.sempatapps.server.db.Kebutuhan
import com.sempatapps.server.db.Lokasi
import com.sempatapps.server.db.Notifikasi
import com.sempatapps.server.db.Pengajuan
import com.sempatapps.server.db.Pesan
import com.sempatapps.server.db.StatusDonasi
import com.sempatapps.server.db.StatusPengajuan
import com.sempatapps.server.db.Users
import com.sempatapps.server.foto.FotoService
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.mindrot.jbcrypt.BCrypt
import org.slf4j.LoggerFactory
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Akun contoh di sekitar Medan, supaya peta dan daftar pangan tidak kosong waktu demo dan uji coba.
 *
 * Nama dan ceritanya karangan; wajahnya ilustrasi, bukan foto orang. Semua ditandai `users.contoh = true`.
 * Nomornya berawalan 0800-0000: di Indonesia 0800 bukan nomor HP, jadi tidak mungkin milik seseorang
 * dan WhatsApp tidak pernah terkirim ke orang asing.
 *
 * Nyalakan dengan DATA_CONTOH=true. Aman dijalankan berulang: kalau sudah ada, hanya batas ambilnya
 * yang diperpanjang. Password semua akun contoh diambil dari CONTOH_PASSWORD; kalau kosong, dibuat acak
 * dan tidak ada yang bisa masuk.
 */
class DataContoh(private val db: Database, private val foto: FotoService, password: String?) {
    private val log = LoggerFactory.getLogger(DataContoh::class.java)
    private val passwordHash = BCrypt.hashpw(password ?: UUID.randomUUID().toString(), BCrypt.gensalt())

    /** Isi sekali, lalu segarkan batas ambilnya tiap 2 jam supaya daftar pangan contoh tidak habis. */
    fun jaga() {
        isi()
        Executors.newSingleThreadScheduledExecutor { Thread(it, "data-contoh").apply { isDaemon = true } }
            .scheduleWithFixedDelay({ runCatching { segarkan() } }, 2, 2, TimeUnit.HOURS)
    }

    /** @return true kalau data baru dibuat, false kalau sebelumnya sudah ada. */
    fun isi(): Boolean {
        val sudahAda = transaction(db) { Users.selectAll().where { Users.contoh eq true }.any() }
        if (sudahAda) {
            segarkan()
            return false
        }
        // Foto ditulis ke disk dulu; alamatnya baru dipakai di dalam transaksi.
        val alamatFoto = (DONATUR.map { it.foto } + PENERIMA.map { it.foto } + PANGAN.mapNotNull { it.foto })
            .distinct().associateWith(::simpanFoto)
        transaction(db) { tulis(alamatFoto) }
        log.info("Data contoh dibuat: {} donatur, {} penerima, {} pangan", DONATUR.size, PENERIMA.size, PANGAN.size)
        return true
    }

    private fun tulis(alamatFoto: Map<String, String?>) {
        val sekarang = Instant.now()
        val idOrang = (DONATUR + PENERIMA).mapIndexed { i, o ->
            val id = UUID.randomUUID()
            Users.insert {
                it[Users.id] = id
                it[peran] = if (i < DONATUR.size) "DONOR" else "RECIPIENT"
                it[noHp] = "628000000%04d".format(i + 1)
                it[nama] = o.nama
                it[kabupatenKota] = "Kota Medan"
                it[Users.passwordHash] = this@DataContoh.passwordHash
                it[fotoProfil] = alamatFoto[o.foto]
                it[contoh] = true
                it[dibuatPada] = sekarang - Duration.ofDays(20L + i * 3)
            }
            Lokasi.insert {
                it[userId] = id
                it[latitude] = o.lat
                it[longitude] = o.lng
                it[alamat] = o.alamat
                it[patokan] = o.patokan
            }
            o.butuh?.let { b ->
                Kebutuhan.insert {
                    it[userId] = id
                    it[kategori] = b.kategori
                    it[jumlahOrang] = b.orang
                    it[keterangan] = b.keterangan
                    it[diperbaruiPada] = sekarang - Duration.ofHours(3L + i)
                }
            }
            o.foto to id
        }.toMap()

        PANGAN.forEach { p ->
            val pemilik = DONATUR.first { it.foto == p.donatur }
            val idDonasi = UUID.randomUUID()
            val dibuat = sekarang - Duration.ofHours(p.jamLalu)
            Donasi.insert {
                it[id] = idDonasi
                it[donaturId] = idOrang.getValue(p.donatur)
                it[nama] = p.nama
                it[kategori] = p.kategori
                it[jumlah] = p.jumlah
                it[beratGram] = p.gram
                it[catatan] = p.catatan
                it[fotoUrl] = p.foto?.let(alamatFoto::get)
                it[alamatAmbil] = pemilik.alamat
                it[latitude] = pemilik.lat
                it[longitude] = pemilik.lng
                it[batasAmbil] = dibuat + Duration.ofHours(p.jamLalu + p.sisaJam)
                it[radiusKm] = 10
                it[status] = when {
                    p.diminta == null || p.diminta.status == StatusPengajuan.MENUNGGU -> StatusDonasi.TERSEDIA
                    p.diminta.status == StatusPengajuan.DITERIMA -> StatusDonasi.SELESAI
                    else -> StatusDonasi.DIPROSES
                }
                it[dibuatPada] = dibuat
                it[diperbaruiPada] = dibuat
            }
            p.diminta?.let { m ->
                val idAju = UUID.randomUUID()
                val waktu = dibuat + Duration.ofMinutes(25)
                Pengajuan.insert {
                    it[id] = idAju
                    it[donasiId] = idDonasi
                    it[penerimaId] = idOrang.getValue(m.penerima)
                    it[catatan] = m.alasan
                    it[status] = m.status
                    it[dibuatPada] = waktu
                    it[diperbaruiPada] = waktu + Duration.ofMinutes(10)
                }
                m.obrolan.forEachIndexed { i, (dariDonatur, teks) ->
                    Pesan.insert {
                        it[id] = UUID.randomUUID()
                        it[pengajuanId] = idAju
                        it[pengirimId] = idOrang.getValue(if (dariDonatur) p.donatur else m.penerima)
                        it[isi] = teks
                        it[dibaca] = i < m.obrolan.lastIndex
                        it[dibuatPada] = waktu + Duration.ofMinutes(12L + i * 4)
                    }
                }
                Notifikasi.insert {
                    it[id] = UUID.randomUUID()
                    it[userId] = idOrang.getValue(p.donatur)
                    it[judul] = "Ada yang minta panganmu"
                    it[pesan] = "${PENERIMA.first { o -> o.foto == m.penerima }.nama} meminta ${p.nama}. Lihat dan jawab, ya."
                    it[dibuatPada] = waktu
                    it[tujuan] = "donasi:$idDonasi"
                }
            }
        }
    }

    /** Pangan contoh yang sudah lewat batas ambil diberi batas baru. Data pengguna sungguhan tidak disentuh. */
    internal fun segarkan() = transaction(db) {
        val idContoh = Users.selectAll().where { Users.contoh eq true }.map { it[Users.id] }
        val sekarang = Instant.now()
        Donasi.selectAll()
            .where { (Donasi.donaturId inList idContoh) and (Donasi.status eq StatusDonasi.TERSEDIA) and (Donasi.batasAmbil less sekarang) }
            .map { it[Donasi.id] }
            .forEachIndexed { i, idDonasi ->
                Donasi.update({ Donasi.id eq idDonasi }) {
                    it[dibuatPada] = sekarang - Duration.ofMinutes(20L + i * 35)
                    it[batasAmbil] = sekarang + Duration.ofHours(5L + i * 4)
                }
            }
    }

    private fun simpanFoto(nama: String): String? =
        javaClass.getResourceAsStream("/contoh/$nama.png")?.use { foto.simpan(it.readBytes()) }

    private class Butuh(val kategori: String, val orang: Int, val keterangan: String)

    private class Orang(
        val foto: String,
        val nama: String,
        val lat: Double,
        val lng: Double,
        val alamat: String,
        val patokan: String,
        val butuh: Butuh? = null,
    )

    private class Minta(
        val penerima: String,
        val status: String,
        val alasan: String,
        /** true = dari donatur, false = dari penerima. */
        val obrolan: List<Pair<Boolean, String>> = emptyList(),
    )

    private class PanganContoh(
        val donatur: String,
        val nama: String,
        val kategori: String,
        val jumlah: String,
        val gram: Int,
        val catatan: String,
        val jamLalu: Long,
        val sisaJam: Long,
        val foto: String? = null,
        val diminta: Minta? = null,
    )

    private companion object {
        const val SIAP_SAJI = "Makanan Siap Saji"
        const val ROTI = "Roti & Kue"
        const val SAYUR = "Sayur & Buah"
        const val POKOK = "Kebutuhan Pokok"

        // Alamat sengaja tanpa nomor rumah, supaya tidak menunjuk rumah orang sungguhan.
        val DONATUR = listOf(
            Orang("ratna", "Dapur Bu Ratna", 3.5668, 98.6561, "Jl. Dr. Mansyur, Padang Bulan Selayang I, Medan Selayang", "Warung hijau, sebelah fotokopi"),
            Orang("hendra", "Hendra Tani Segar", 3.5561, 98.6318, "Jl. Setia Budi, Tanjung Sari, Medan Selayang", "Lapak sayur dekat simpang"),
            Orang("debora", "Debora Simanjuntak", 3.5742, 98.6602, "Jl. Jamin Ginting, Titi Rantai, Medan Baru", "Rumah pagar putih"),
            Orang("yusuf", "Toko Roti Pak Yusuf", 3.5883, 98.6527, "Jl. Gatot Subroto, Sei Sikambing, Medan Petisah", "Ruko paling ujung"),
            Orang("melati", "Katering Melati", 3.5487, 98.6604, "Jl. Bunga Cempaka, Padang Bulan Selayang II, Medan Selayang", "Dapur di samping rumah"),
            Orang("lina", "Lina Wijaya", 3.5931, 98.6704, "Jl. Zainul Arifin, Madras Hulu, Medan Polonia", "Seberang minimarket"),
            Orang("rizky", "Kedai Kopi Rizky", 3.5609, 98.6489, "Jl. Pembangunan, Padang Bulan, Medan Baru", "Kedai dengan kursi kayu"),
        )

        val PENERIMA = listOf(
            Orang(
                "siti", "Siti Aminah", 3.5632, 98.6527, "Jl. Harmonika, Padang Bulan Selayang I, Medan Selayang", "Gang sebelah musala",
                Butuh(SIAP_SAJI, 4, "Untuk makan malam saya dan tiga anak."),
            ),
            Orang(
                "joko", "Pak Joko Santoso", 3.5574, 98.6571, "Jl. Bunga Ester, Padang Bulan Selayang II, Medan Selayang", "Dekat pos ronda",
                Butuh(POKOK, 2, "Beras atau telur, sedikit pun sangat membantu."),
            ),
            Orang(
                "nur", "Panti Asuhan Nurul Ilmi", 3.5521, 98.6452, "Jl. Flamboyan, Tanjung Selamat, Medan Tuntungan", "Bangunan cat krem dua lantai",
                Butuh(SIAP_SAJI, 28, "Anak-anak makan siang jam 12.00. Bisa dijemput pengurus."),
            ),
            Orang(
                "ucok", "Ucok Siregar", 3.5796, 98.6573, "Jl. Sei Padang, Babura, Medan Baru", "Kos tingkat dua",
                Butuh(SIAP_SAJI, 1, "Mahasiswa rantau, kiriman sedang telat."),
            ),
            Orang(
                "maria", "Opung Maria Sitorus", 3.5708, 98.6487, "Jl. Berdikari, Padang Bulan, Medan Baru", "Rumah kayu dekat warung",
                Butuh(SAYUR, 2, "Sayur atau buah yang lunak untuk lansia."),
            ),
            Orang(
                "dewi", "Dewi Lestari", 3.5843, 98.6641, "Jl. Iskandar Muda, Darat, Medan Baru", "Di atas toko kain",
                Butuh(ROTI, 3, "Buat bekal sekolah anak."),
            ),
            Orang("fitri", "Fitri Handayani", 3.5467, 98.6538, "Jl. Ngumban Surbakti, Sempakata, Medan Selayang", "Sebelah bengkel"),
        )

        val PANGAN = listOf(
            PanganContoh(
                "ratna", "Nasi ayam sambal", SIAP_SAJI, "8 bungkus", 2800,
                "Dimasak jam 11 siang. Sambalnya dipisah, jadi aman untuk anak-anak.", 2, 5,
                diminta = Minta("siti", StatusPengajuan.MENUNGGU, "Untuk makan malam anak-anak, Bu. Saya bisa ambil habis magrib."),
            ),
            PanganContoh(
                "yusuf", "Roti tawar dan roti sobek", ROTI, "12 bungkus", 4200,
                "Sisa produksi pagi ini, belum dibuka. Bawa tas sendiri, ya.", 4, 20, foto = "bread_photo",
                diminta = Minta("dewi", StatusPengajuan.MENUNGGU, "Buat bekal anak sekolah besok, Pak. Cukup 3 bungkus juga tidak apa-apa."),
            ),
            PanganContoh(
                "hendra", "Sayur campur dan tomat", SAYUR, "6 kg", 6000,
                "Sebagian tomat sudah matang sekali, enak dimasak hari ini.", 6, 28, foto = "veggie_photo",
                diminta = Minta("maria", StatusPengajuan.MENUNGGU, "Kalau ada wortel atau labu, Opung mau, Nak."),
            ),
            PanganContoh(
                "melati", "Nasi kotak sisa acara", SIAP_SAJI, "15 kotak", 6000,
                "Isi ayam bakar, capcay, dan buah. Dimasak pagi tadi, masih tertutup.", 3, 4,
                diminta = Minta(
                    "nur", StatusPengajuan.DISETUJUI, "Untuk makan siang anak-anak panti. Ada pengurus yang menjemput naik motor.",
                    listOf(
                        true to "Assalamualaikum, nasi kotaknya sudah saya siapkan 15 ya.",
                        false to "Waalaikumsalam. Alhamdulillah, terima kasih banyak, Bu.",
                        false to "Pengurus kami berangkat jam setengah 12, naik motor pakai tas besar.",
                        true to "Baik, langsung ke dapur di samping rumah saja. Nanti saya tunggu di depan.",
                    ),
                ),
            ),
            PanganContoh(
                "debora", "Telur dan beras", POKOK, "5 kg beras, 1 papan telur", 6800,
                "Belanja bulanan kelebihan. Semua belum dibuka.", 9, 60,
                diminta = Minta(
                    "joko", StatusPengajuan.DISETUJUI, "Untuk saya dan istri. Bisa ambil sore setelah kerja.",
                    listOf(
                        false to "Sore, Kak. Saya bisa ambil sekitar jam 5, boleh?",
                        true to "Boleh, Pak. Jam 5 saya sudah di rumah.",
                        true to "Telurnya saya ikat biar tidak goyang di motor.",
                    ),
                ),
            ),
            PanganContoh(
                "lina", "Pisang dan jeruk", SAYUR, "3 kg", 3000,
                "Dari kebun orang tua. Jeruknya manis, kulit agak kusam saja.", 5, 40,
            ),
            PanganContoh(
                "rizky", "Roti panggang telur", ROTI, "6 potong", 900,
                "Dibuat jam 3 sore, paling enak dimakan hari ini.", 1, 4, foto = "bread_photo_alt",
            ),
            PanganContoh(
                "ratna", "Sayur lodeh dan tempe", SIAP_SAJI, "5 porsi", 2000,
                "Bawa wadah sendiri kalau ada.", 1, 6,
            ),
            PanganContoh(
                "ratna", "Lontong sayur", SIAP_SAJI, "6 porsi", 2400,
                "", 30, -24,
                diminta = Minta(
                    "ucok", StatusPengajuan.DITERIMA, "Buat sarapan saya dan teman kos.",
                    listOf(
                        true to "Sudah siap ya, Bang. Ambil sebelum jam 9.",
                        false to "Otw, Bu. Lima menit lagi sampai.",
                        false to "Sudah saya terima. Enak kali, Bu, terima kasih!",
                    ),
                ),
            ),
            PanganContoh(
                "yusuf", "Donat gula", ROTI, "20 buah", 1600, "", 52, -40,
                diminta = Minta("nur", StatusPengajuan.DITERIMA, "Untuk anak-anak panti."),
            ),
        )
    }
}
