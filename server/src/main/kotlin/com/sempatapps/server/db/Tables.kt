package com.sempatapps.server.db

import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestamp

object Users : Table("users") {
    val id = uuid("id")
    val peran = varchar("peran", 16) // DONOR / RECIPIENT, sama dengan HomeRole di app
    val noHp = varchar("no_hp", 20).uniqueIndex()

    // NIK tidak disimpan utuh. nikHash untuk cek "NIK sudah terdaftar", nikTampil untuk ditampilkan di profil.
    // KTP tidak wajib (hanya mempercepat pengisian), jadi ketiganya boleh null.
    val nikHash = varchar("nik_hash", 64).nullable().uniqueIndex()
    val nikTampil = varchar("nik_tampil", 24).nullable()

    val nama = varchar("nama", 100)
    val tanggalLahir = date("tanggal_lahir").nullable()
    val kabupatenKota = varchar("kabupaten_kota", 100)
    val passwordHash = varchar("password_hash", 72)
    /** Alamat foto profil, mis. "/foto/<uuid>.jpg" (filenya di folder FOTO_DIR, lihat FotoService). null = belum ada. */
    val fotoProfil = varchar("foto_profil", 100).nullable()
    /** true = akun contoh dari DataContoh.kt (bukan orang sungguhan), tidak pernah dikirimi WhatsApp. */
    val contoh = bool("contoh").default(false)
    /** Lihat [StatusAkun]. */
    val status = varchar("status", 16).default(StatusAkun.AKTIF)
    /** Token sesi yang dibuat sebelum waktu ini tidak berlaku lagi (password diganti). */
    val sesiSejak = timestamp("sesi_sejak").nullable()
    val dibuatPada = timestamp("dibuat_pada")

    override val primaryKey = PrimaryKey(id)
}

object Lokasi : Table("lokasi") {
    val userId = uuid("user_id").references(Users.id)
    val latitude = double("latitude")
    val longitude = double("longitude")
    val alamat = varchar("alamat", 255)
    val patokan = varchar("patokan", 255)

    override val primaryKey = PrimaryKey(userId)
}

/** Satu nomor HP hanya punya satu kode aktif. Kirim ulang = kode lama ditimpa. */
object KodeOtp : Table("kode_otp") {
    val noHp = varchar("no_hp", 20)
    val kodeHash = varchar("kode_hash", 72)
    val berlakuSampai = timestamp("berlaku_sampai")
    val dikirimPada = timestamp("dikirim_pada")
    val salahCoba = integer("salah_coba").default(0)

    override val primaryKey = PrimaryKey(noHp)
}

/** Pangan yang dibagikan donatur. Status: lihat [StatusDonasi]. */
object Donasi : Table("donasi") {
    val id = uuid("id")
    val donaturId = uuid("donatur_id").references(Users.id).index()
    val nama = varchar("nama", 100)
    val kategori = varchar("kategori", 50)
    /** Teks bebas untuk ditampilkan, mis. "2 bungkus" atau "250 g". */
    val jumlah = varchar("jumlah", 50)
    /** Dipakai untuk ringkasan "sudah mendonasikan 8 kg" di beranda donatur. */
    val beratGram = integer("berat_gram")
    val catatan = varchar("catatan", 500).default("")
    val fotoUrl = varchar("foto_url", 500).nullable()
    val alamatAmbil = varchar("alamat_ambil", 255)
    val patokan = varchar("patokan", 255).default("")
    val latitude = double("latitude")
    val longitude = double("longitude")
    val batasAmbil = timestamp("batas_ambil")
    /** Sejauh apa donasi ini ditawarkan ke penerima. Dipilih donatur: 1, 3, 5, atau 10 km. */
    val radiusKm = integer("radius_km").default(10)
    val status = varchar("status", 16).index()
    /** true = tidak tampil ke penerima karena banyak dilaporkan, menunggu diperiksa pengelola. */
    val disembunyikan = bool("disembunyikan").default(false)
    /** Pengingat terakhir yang sudah dikirim, lihat PenjagaWaktu. 0 = belum ada. */
    val pengingat = integer("pengingat").default(0)
    val dibuatPada = timestamp("dibuat_pada")
    val diperbaruiPada = timestamp("diperbarui_pada")

    override val primaryKey = PrimaryKey(id)
}

/** Permintaan penerima atas satu donasi. Status: lihat [StatusPengajuan]. */
object Pengajuan : Table("pengajuan") {
    val id = uuid("id")
    val donasiId = uuid("donasi_id").references(Donasi.id).index()
    val penerimaId = uuid("penerima_id").references(Users.id).index()
    val catatan = varchar("catatan", 500).default("")
    val buktiUrl = varchar("bukti_url", 500).nullable()
    val status = varchar("status", 16)
    val dibuatPada = timestamp("dibuat_pada")
    val diperbaruiPada = timestamp("diperbarui_pada")

    override val primaryKey = PrimaryKey(id)
}

object Notifikasi : Table("notifikasi") {
    val id = uuid("id")
    val userId = uuid("user_id").references(Users.id).index()
    val judul = varchar("judul", 100)
    val pesan = varchar("pesan", 255)
    val dibaca = bool("dibaca").default(false)
    /** Layar yang dibuka waktu notifikasi ditekan, mis. "donasi:<id>" atau "pengajuan:<id>". */
    val tujuan = varchar("tujuan", 80).nullable()
    val dibuatPada = timestamp("dibuat_pada")

    override val primaryKey = PrimaryKey(id)
}

/** Chat antara donatur dan penerima, satu percakapan per pengajuan yang sudah disetujui. */
object Pesan : Table("pesan") {
    val id = uuid("id")
    val pengajuanId = uuid("pengajuan_id").references(Pengajuan.id).index()
    val pengirimId = uuid("pengirim_id").references(Users.id)
    val isi = varchar("isi", 1000)
    val dibaca = bool("dibaca").default(false)
    val dibuatPada = timestamp("dibuat_pada")

    override val primaryKey = PrimaryKey(id)
}

/**
 * "Saya sedang butuh pangan" dari penerima. Hanya penerima yang menyalakan ini
 * yang terlihat di peta Sekitar milik donatur.
 */
object Kebutuhan : Table("kebutuhan") {
    val userId = uuid("user_id").references(Users.id)
    val kategori = varchar("kategori", 50)
    val jumlahOrang = integer("jumlah_orang")
    val keterangan = varchar("keterangan", 300).default("")
    val aktif = bool("aktif").default(true)
    val diperbaruiPada = timestamp("diperbarui_pada")

    override val primaryKey = PrimaryKey(userId)
}

/** Token Firebase tiap HP yang sedang masuk, untuk push notification. */
object Perangkat : Table("perangkat") {
    val token = varchar("token", 512)
    val userId = uuid("user_id").references(Users.id).index()
    val diperbaruiPada = timestamp("diperbarui_pada")

    override val primaryKey = PrimaryKey(token)
}

/** Laporan pengguna dan permintaan bantuan, dibaca pengelola di /admin. */
object Laporan : Table("laporan") {
    val id = uuid("id")
    val jenis = varchar("jenis", 16) // lihat [JenisLaporan]
    val pelaporId = uuid("pelapor_id").references(Users.id).index()
    val donasiId = uuid("donasi_id").references(Donasi.id).nullable().index()
    val terlaporId = uuid("terlapor_id").references(Users.id).nullable()
    val alasan = varchar("alasan", 80)
    val keterangan = varchar("keterangan", 500).default("")
    /** Sudah diperiksa pengelola. */
    val selesai = bool("selesai").default(false)
    val dibuatPada = timestamp("dibuat_pada")

    override val primaryKey = PrimaryKey(id)
}

object JenisLaporan {
    const val PANGAN = "PANGAN"
    const val ORANG = "ORANG"
    const val BANTUAN = "BANTUAN"
}

object StatusAkun {
    const val AKTIF = "AKTIF"
    const val DIBLOKIR = "DIBLOKIR" // oleh pengelola
    const val DIHAPUS = "DIHAPUS"   // oleh orangnya sendiri, data pribadinya sudah dikosongkan
}

object StatusDonasi {
    const val TERSEDIA = "TERSEDIA"     // bisa diajukan penerima
    const val DIPROSES = "DIPROSES"     // satu pengajuan sudah disetujui, menunggu diambil
    const val SELESAI = "SELESAI"       // sudah diterima penerima
    const val DIBATALKAN = "DIBATALKAN"
    const val HABIS = "HABIS"           // waktu ambilnya lewat; donatur bisa menambah waktu
    const val DIHAPUS = "DIHAPUS"       // dihapus pengelola karena melanggar aturan
}

object StatusPengajuan {
    const val MENUNGGU = "MENUNGGU"
    const val DISETUJUI = "DISETUJUI"
    const val DITOLAK = "DITOLAK"
    const val DITERIMA = "DITERIMA"     // pangan sudah di tangan penerima
    const val DIBATALKAN = "DIBATALKAN"
    const val HABIS = "HABIS"           // waktu ambil lewat sebelum donatur menjawab
    const val TIDAK_DATANG = "TIDAK_DATANG" // disetujui, tapi penerima tidak mengambil
    val AKTIF = listOf(MENUNGGU, DISETUJUI)
    /** Alamat tepat, nomor HP, dan chat baru terbuka di status ini. */
    val TERHUBUNG = listOf(DISETUJUI, DITERIMA)
}

/** Urutan penting: tabel yang direferensikan dibuat lebih dulu. */
val SEMUA_TABEL = arrayOf(Users, Lokasi, KodeOtp, Donasi, Pengajuan, Notifikasi, Pesan, Kebutuhan, Perangkat, Laporan)
