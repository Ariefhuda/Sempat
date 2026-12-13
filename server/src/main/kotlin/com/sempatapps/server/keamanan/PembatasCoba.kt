package com.sempatapps.server.keamanan

import com.sempatapps.server.auth.ApiException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/** Menahan tebak-tebakan password: setelah [maks] kali salah dalam [rentang], harus menunggu. */
class PembatasCoba(
    private val maks: Int,
    private val rentang: Duration = Duration.ofMinutes(15),
    private val clock: Clock = Clock.systemUTC(),
) {
    private val salah = ConcurrentHashMap<String, List<Instant>>()

    fun periksa(kunci: String) {
        val batas = clock.instant() - rentang
        if (salah[kunci].orEmpty().count { it >= batas } >= maks) {
            throw ApiException(429, "Terlalu sering salah. Coba lagi ${rentang.toMinutes()} menit lagi.")
        }
    }

    fun catatSalah(kunci: String) {
        val batas = clock.instant() - rentang
        salah.entries.removeIf { (_, waktu) -> waktu.all { it < batas } }
        salah.compute(kunci) { _, lama -> lama.orEmpty().filter { it >= batas } + clock.instant() }
    }

    fun berhasil(kunci: String) {
        salah.remove(kunci)
    }
}
