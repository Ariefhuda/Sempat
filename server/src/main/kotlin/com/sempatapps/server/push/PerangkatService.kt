package com.sempatapps.server.push

import com.sempatapps.server.auth.ApiException
import com.sempatapps.server.db.Perangkat
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.upsert
import java.time.Instant
import java.util.UUID

@Serializable
data class PerangkatRequest(val token: String)

class PerangkatService(private val db: Database) {

    /** Satu HP = satu token. Kalau HP dipakai masuk akun lain, tokennya pindah ke akun itu. */
    fun daftarkan(userId: UUID, token: String) {
        if (token.isBlank() || token.length > 512) throw ApiException(400, "Token perangkat tidak valid")
        transaction(db) {
            Perangkat.upsert {
                it[Perangkat.token] = token
                it[Perangkat.userId] = userId
                it[diperbaruiPada] = Instant.now()
            }
        }
    }

    /** Dipanggil waktu keluar akun, supaya HP ini tidak menerima notifikasi akun itu lagi. */
    fun hapus(userId: UUID, token: String) {
        transaction(db) { Perangkat.deleteWhere { (Perangkat.token eq token) and (Perangkat.userId eq userId) } }
    }
}
