package com.sempatapps.navigation

import com.sempatapps.domain.model.HomeRole
import kotlinx.serialization.Serializable

@Serializable
object SplashRoute

@Serializable
object OnboardingRoute

@Serializable
object LoginRoute

// ---- Daftar akun (semua langkah ada di dalam RegisterGraph, berbagi satu RegisterViewModel) ----

@Serializable
object RegisterGraph

/** Pilih peran: Donatur / Penerima. */
@Serializable
object RegisterRoute

@Serializable
object FotoKtpRoute

@Serializable
object HasilKtpRoute

@Serializable
object LokasiRoute

@Serializable
object PilihAlamatRoute

@Serializable
object KodeVerifikasiRoute

@Serializable
object BuatPasswordRoute

// ---- Setelah masuk (lihat UtamaNavGraph.kt) ----

@Serializable
data class HomeRoute(val role: HomeRole)

@Serializable
object BerandaRoute

@Serializable
object SekitarRoute

/** Tab donatur: semua pangan yang pernah dibagikan. */
@Serializable
object PanganSayaRoute

/** Tab penerima: cari pangan. */
@Serializable
object CariRoute

/** Tab penerima: semua permintaan. */
@Serializable
object BantuanRoute

@Serializable
object ProfilRoute

/** Donatur: satu pangan beserta permintaan yang masuk. */
@Serializable
data class DonasiRoute(val id: String)

/** Penerima: rincian satu pangan sebelum diminta. */
@Serializable
data class PanganRoute(val id: String)

/** Satu permintaan, dari dikirim sampai pangan diterima. */
@Serializable
data class PengambilanRoute(val id: String)

/** Formulir bagikan pangan; pemilih tempatnya ada di graph yang sama supaya isiannya tidak hilang. */
@Serializable
object BagikanGraph

@Serializable
object BagikanRoute

@Serializable
object BagikanTempatRoute

@Serializable
object UbahAlamatRoute

@Serializable
object KebutuhanRoute

@Serializable
object DaftarChatRoute

@Serializable
data class ChatRoute(val id: String)

@Serializable
object NotifikasiRoute

@Serializable
object PertanyaanRoute
