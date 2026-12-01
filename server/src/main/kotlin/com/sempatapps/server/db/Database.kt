package com.sempatapps.server.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction

fun connectDatabase(url: String, user: String, password: String): Database {
    val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = url
            username = user
            this.password = password
            maximumPoolSize = 5
        },
    )
    val db = Database.connect(dataSource)
    // Tabel dan kolom baru dibuat otomatis waktu server nyala (data lama tidak diubah),
    // jadi database yang sudah jalan ikut dapat kolom baru, mis. users.foto_profil.
    // Kalau nanti struktur tabel sering berubah, ganti pakai migrasi (mis. Flyway).
    transaction(db) {
        @Suppress("DEPRECATION")
        SchemaUtils.createMissingTablesAndColumns(*SEMUA_TABEL)
    }
    return db
}
