package com.sempatapps.data.repository

import com.sempatapps.data.local.SessionStore
import com.sempatapps.data.remote.ApiException
import com.sempatapps.data.remote.SempatApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Satu-satunya jalan layar ke server setelah masuk. Token sesinya dipasangkan di sini:
 *
 *     repository.pakai { donasiSaya(it) }
 */
@Singleton
class SempatRepository @Inject constructor(
    private val api: SempatApi,
    private val sessions: SessionStore,
) {
    private val _sesiBerakhir = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** Token ditolak server (kedaluwarsa, password diganti, akun dihentikan). Isinya sebabnya, untuk ditampilkan. */
    val sesiBerakhir = _sesiBerakhir.asSharedFlow()

    suspend fun <T> pakai(aksi: suspend SempatApi.(token: String) -> T): T {
        val sesi = sessions.ambil()
        if (sesi == null) {
            _sesiBerakhir.tryEmit(HARUS_MASUK)
            throw ApiException(HARUS_MASUK, 401)
        }
        return try {
            api.aksi(sesi.token)
        } catch (e: ApiException) {
            if (e.kode == 401) _sesiBerakhir.tryEmit(e.message ?: HARUS_MASUK)
            throw e
        }
    }

    private companion object {
        const val HARUS_MASUK = "Sesi berakhir. Silakan masuk lagi."
    }
}

/** Keadaan data di satu layar: sedang dimuat, siap, atau gagal dengan pesan yang bisa dibaca pengguna. */
sealed interface Muat<out T> {
    data object Memuat : Muat<Nothing>
    data class Siap<T>(val isi: T) : Muat<T>
    data class Gagal(val pesan: String) : Muat<Nothing>
}

val <T> Muat<T>.isiAtauNull: T? get() = (this as? Muat.Siap)?.isi

/**
 * Muat data ke flow ini. Kalau data lama sudah ada, data itu tetap tampil selama memuat ulang,
 * juga kalau gagal (mis. sinyal hilang), jadi layar tidak berkedip atau mendadak kosong.
 */
suspend fun <T> MutableStateFlow<Muat<T>>.muat(ambil: suspend () -> T) {
    if (value !is Muat.Siap) value = Muat.Memuat
    try {
        value = Muat.Siap(ambil())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (value !is Muat.Siap) value = Muat.Gagal(e.pesanPengguna())
    }
}

/** Pesan untuk pengguna; error teknis tidak pernah ditampilkan mentah. */
fun Throwable.pesanPengguna(): String = when (this) {
    is ApiException -> message ?: "Terjadi kesalahan. Coba lagi."
    is IOException -> "Tidak bisa terhubung ke server. Cek koneksi internetmu."
    else -> "Terjadi kesalahan. Coba lagi."
}
