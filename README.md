# Sempat

Sempat adalah aplikasi Android untuk menyalurkan makanan berlebih kepada orang yang membutuhkan. Donatur memotret makanannya, aplikasi mengenali jenis makanan itu dan mengisi formulir donasi, lalu penerima di sekitar bisa mengajukan pengambilan. Semua makanan dibagikan gratis. Tidak ada jual beli di aplikasi ini.

"Setiap Makanan Punya KeSEMPATan"

![Platform](https://img.shields.io/badge/platform-Android-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0%2B-7F52FF)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)

Aplikasi Android dan server-nya sudah jalan dari ujung ke ujung: daftar, berbagi, meminta, menyetujui, chat, sampai pangan diambil.

## Latar belakang

Restoran, toko roti, katering, dan rumah tangga sering punya makanan yang masih layak tetapi tidak habis. Makanan itu biasanya berakhir di tempat sampah, padahal di lingkungan yang sama ada orang yang kesulitan makan hari itu.

Masalahnya jarang soal niat. Orang yang mau berbagi tidak tahu harus memberi ke siapa, dan mengumumkan donasi satu per satu itu merepotkan. Sempat dibuat supaya membagikan makanan cukup dengan satu foto.

## Cara kerja

### Mendaftar

Cukup nama, nomor HP, dan lokasi. KTP tidak wajib; memotretnya hanya mempercepat pengisian. Kartunya dibaca di HP dan fotonya tidak dikirim ke mana pun. Lokasi bisa diisi dari posisi HP sekarang, dari alamat KTP, atau dipilih sendiri di peta. Nomor HP diperiksa dengan kode OTP lewat WhatsApp.

### Membagikan pangan

1. Donatur mengisi nama, jenis, dan banyaknya. Foto boleh dilewati.
2. Donatur memilih batas waktu dan tempat ambil, lalu mencentang tiga syarat kelayakan.
3. Donatur menentukan jarak tawarannya (1 sampai 10 km) dan membagikannya.

Kalau ada foto, donatur bisa meminta saran AI tentang kondisi pangannya. AI hanya memberi saran. Keputusan layak atau tidak tetap di tangan donatur, dan tombol bagikan tidak pernah bergantung pada jawaban AI.

### Menerima pangan

1. Penerima melihat pangan terdekat di daftar atau peta, lalu memintanya.
2. Donatur menyetujui atau menolak. Alamat lengkap dan nomor HP baru terlihat setelah disetujui.
3. Keduanya janjian lewat chat, lalu penerima menekan "Sudah kuambil" setelah pangannya diterima.

Penerima juga bisa menulis kebutuhannya, supaya donatur di sekitar bisa melihat siapa yang butuh apa.

### Peta sekitar

Petanya 3D dan mengikuti posisi HP. Orang di sekitar tampil dengan foto profilnya, di letak yang sengaja digeser sedikit demi keamanan.

## Tech stack

| Bagian | Teknologi |
| --- | --- |
| Bahasa | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Arsitektur | MVVM, Hilt, Ktor client |
| Peta | MapLibre, data OpenStreetMap lewat OpenFreeMap (gratis, tanpa kunci) |
| Baca KTP | CameraX, ML Kit Text Recognition di perangkat |
| Push | Firebase Cloud Messaging |
| Server | Ktor, Exposed, MySQL 8.4 ([server/README.md](server/README.md)) |
| Saran AI | Gemini, dipanggil dari server supaya kuncinya tidak ada di APK |

## Struktur project

```
app/src/main/java/com/sempatapps/
├── core/
│   ├── designsystem/  Warna, huruf, dan komponen UI bersama (Kartu, Peta3D, tombol)
│   ├── di/            Modul Hilt
│   └── util/          Foto, izin, telepon, petunjuk jalan
├── data/              Sesi, lokasi dan geocoding, API, repository
├── domain/model/      Model data dan cara menulis waktu, jarak, berat
├── ai/ktp/            Pembaca KTP (ML Kit)
├── navigation/        AppNavGraph (sebelum masuk), UtamaNavGraph (setelah masuk)
├── push/              Penerima push notification
└── presentation/
    ├── onboarding/, auth/  Pembuka, daftar, masuk
    ├── akun/          Data akun bersama
    ├── donatur/       Beranda, bagikan pangan, daftar pangan
    ├── penerima/      Beranda, cari pangan, bantuan, kebutuhan
    └── umum/          Sekitar, chat, pengambilan, notifikasi, profil, pertanyaan umum
server/                Server API
```

## Menjalankan

1. Buka project di Android Studio.
2. Isi alamat server di `local.properties` (tidak ikut di-commit): `sempat.apiUrl=https://alamat-server/`. Tanpa ini app memakai `http://10.0.2.2:8080/`, yaitu server di laptop yang dibuka dari emulator.
3. Supaya push jalan, taruh `google-services.json` dari Firebase di folder `app/`. Tanpa berkas itu app tetap bisa di-build, hanya push-nya mati.

Semua versi library ada di `gradle/libs.versions.toml`. Tambah library baru di sana, lalu panggil lewat `libs.xxx` di `app/build.gradle.kts`.

Build butuh JDK 17 ke atas. Kalau build dari terminal, pakai JDK bawaan Android Studio, misalnya `export JAVA_HOME=/opt/android-studio/jbr`.

## Tim

Kelompok 6. Pembagian kerja per fitur ada di [PEMBAGIAN-TUGAS.md](PEMBAGIAN-TUGAS.md).
