package com.sempatapps.server.push

import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.statements.StatementInterceptor
import org.jetbrains.exposed.sql.transactions.TransactionManager
import java.util.UUID

/**
 * Push notification ke HP pengguna.
 *
 * [tujuan] memberi tahu app layar mana yang dibuka waktu notifikasi ditekan:
 * "donasi:<id>", "pengajuan:<id>", atau "chat:<id pengajuan>".
 */
data class IsiPush(val judul: String, val pesan: String, val tujuan: String? = null)

fun interface PengirimPush {
    /** Tidak boleh memblokir: dipanggil dari dalam request. */
    fun kirim(userId: UUID, isi: IsiPush)
}

/** Dipasang di main() kalau Firebase sudah disetel. Tanpa Firebase, notifikasi tetap muncul di dalam app. */
object Push {
    @Volatile
    var pengirim: PengirimPush? = null

    /**
     * Kirim setelah transaksi yang sedang berjalan berhasil disimpan. Kalau transaksinya batal,
     * pengguna tidak menerima notifikasi untuk sesuatu yang tidak jadi terjadi.
     */
    fun setelahTersimpan(userId: UUID, isi: IsiPush) {
        val tujuan = pengirim ?: return
        TransactionManager.current().registerInterceptor(object : StatementInterceptor {
            override fun afterCommit(transaction: Transaction) = tujuan.kirim(userId, isi)
        })
    }
}
