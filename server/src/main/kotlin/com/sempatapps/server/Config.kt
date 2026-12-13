package com.sempatapps.server

/** Semua setelan server dibaca dari environment variable (lihat .env.example). */
data class Config(
    val port: Int,
    val dbUrl: String,
    val dbUser: String,
    val dbPassword: String,
    val jwtSecret: String,
    /** Kunci untuk meng-hash NIK. Kalau diganti, NIK lama tidak bisa dicocokkan lagi. */
    val nikSecret: String,
    /**
     * true = kode OTP ikut dikirim di response (dan dicetak di log) supaya bisa dites tanpa SMS/WhatsApp.
     * Matikan kalau sudah pakai pengirim OTP sungguhan.
     */
    val otpDevMode: Boolean,
    /** Token Fonnte untuk kirim OTP lewat WhatsApp. Kosong = kode cuma dicetak di log server. */
    val fonnteToken: String?,
    /** Folder penyimpanan foto (profil, pangan, bukti). Di Docker: volume foto-data. */
    val fotoDir: String,
    /** Kunci Gemini untuk saran kondisi pangan. Kosong = tombol cek AI menjawab "sedang tidak tersedia". */
    val geminiApiKey: String?,
    /** JSON service account Firebase (mentah atau base64) untuk push notification. Kosong = tanpa push. */
    val firebaseServiceAccount: String?,
    /** true = isi database dengan akun contoh (sekali saja). Lihat contoh/DataContoh.kt. */
    val dataContoh: Boolean,
    /** Password semua akun contoh. Kosong = akun contoh tidak bisa dimasuki siapa pun. */
    val contohPassword: String?,
    /** Password halaman pengelola (/admin). Kosong = halamannya mati. */
    val adminPassword: String?,
) {
    companion object {
        fun fromEnv(): Config = Config(
            port = env("PORT", "8080").toInt(),
            dbUrl = env("DB_URL", "jdbc:mysql://localhost:3306/sempat"),
            dbUser = env("DB_USER", "sempat"),
            dbPassword = env("DB_PASSWORD"),
            jwtSecret = env("JWT_SECRET"),
            nikSecret = env("NIK_SECRET"),
            otpDevMode = env("OTP_DEV_MODE", "false").toBoolean(),
            fonnteToken = envOpsional("FONNTE_TOKEN"),
            fotoDir = env("FOTO_DIR", "data/foto"),
            geminiApiKey = envOpsional("GEMINI_API_KEY"),
            firebaseServiceAccount = envOpsional("FIREBASE_SERVICE_ACCOUNT"),
            dataContoh = env("DATA_CONTOH", "false").toBoolean(),
            contohPassword = envOpsional("CONTOH_PASSWORD"),
            adminPassword = envOpsional("ADMIN_PASSWORD"),
        )

        private fun envOpsional(name: String): String? = System.getenv(name)?.trim()?.takeIf { it.isNotEmpty() }

        private fun env(name: String, default: String? = null): String =
            System.getenv(name)?.takeIf { it.isNotBlank() }
                ?: default
                ?: error("Environment variable $name belum diisi")
    }
}
