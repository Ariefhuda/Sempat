package com.sempatapps.presentation.penerima

// Profil penerima memakai ProfilDonaturScreen (tampilan sama di Figma), lihat PenerimaNavGraph.
// Data contoh di bawah dipakai kalau server belum bisa dihubungi.

data class User(
    val nama: String,
    val noHp: String,
    val kota: String,
    val peran: String,
    val alamat: String
)

// Akun contoh (karangan)
val userContoh = User(
    nama = "Budi Santoso",
    noHp = "0812-3456-7890",
    kota = "Medan, Sumatera Utara",
    peran = "Penerima",
    alamat = "Jalan Setia Budi, Medan Sunggal, Sumatera Utara"
)
