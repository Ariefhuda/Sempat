package com.sempatapps.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sempatapps.domain.model.HomeRole
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sessionDataStore by preferencesDataStore(name = "sesi")

data class Sesi(val token: String, val peran: HomeRole, val nama: String)

/** Menyimpan sesi login di HP, supaya setelah daftar tidak perlu masuk lagi. */
@Singleton
class SessionStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun simpan(sesi: Sesi, noHp: String) {
        context.sessionDataStore.edit {
            it[NO_HP] = noHp
            it[TOKEN] = sesi.token
            it[PERAN] = sesi.peran.name
            it[NAMA] = sesi.nama
        }
    }

    suspend fun ambil(): Sesi? {
        val prefs = context.sessionDataStore.data.first()
        val token = prefs[TOKEN] ?: return null
        val peran = prefs[PERAN]?.let { runCatching { HomeRole.valueOf(it) }.getOrNull() } ?: return null
        return Sesi(token, peran, prefs[NAMA].orEmpty())
    }

    /** Setelah ganti password server memberi token baru; akunnya tetap sama. */
    suspend fun gantiToken(token: String) {
        context.sessionDataStore.edit { it[TOKEN] = token }
    }

    /** Nama di sesi ikut diganti, supaya sapaan di Beranda langsung benar waktu app dibuka lagi. */
    suspend fun gantiNama(nama: String) {
        context.sessionDataStore.edit { it[NAMA] = nama }
    }

    /** Keluar akun. Nomor HP-nya tetap diingat supaya tidak perlu diketik lagi waktu masuk. */
    suspend fun hapus() {
        context.sessionDataStore.edit {
            it.remove(TOKEN)
            it.remove(PERAN)
            it.remove(NAMA)
        }
    }

    /** Nomor yang terakhir dipakai di HP ini, untuk mengisi kolom nomor HP di layar Masuk. */
    suspend fun noHpTerakhir(): String = context.sessionDataStore.data.first()[NO_HP].orEmpty()

    suspend fun ingatNoHp(noHp: String) {
        context.sessionDataStore.edit { it[NO_HP] = noHp }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("token")
        val PERAN = stringPreferencesKey("peran")
        val NO_HP = stringPreferencesKey("no_hp")
        val NAMA = stringPreferencesKey("nama")
    }
}
