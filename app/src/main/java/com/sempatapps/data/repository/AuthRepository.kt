package com.sempatapps.data.repository

import com.sempatapps.data.local.Sesi
import com.sempatapps.data.local.SessionStore
import com.sempatapps.data.remote.DaftarRequest
import com.sempatapps.data.remote.LokasiDto
import com.sempatapps.data.remote.ApiException
import com.sempatapps.data.remote.SempatApi
import com.sempatapps.data.remote.SesiResponse
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.domain.model.DataDaftar
import javax.inject.Inject
import javax.inject.Singleton

data class OtpTerkirim(val kirimUlangDetik: Int, val kodeDev: String?)

interface AuthRepository {
    suspend fun kirimOtp(noHp: String): OtpTerkirim

    /** @return token verifikasi, dipakai di [daftar]. */
    suspend fun cekOtp(noHp: String, kode: String): String

    /** Daftar akun baru lalu simpan sesinya di HP. */
    suspend fun daftar(tokenVerifikasi: String, data: DataDaftar, password: String)

    /** Masuk dengan nomor HP + password, lalu simpan sesinya di HP. @return peran akun. */
    suspend fun masuk(noHp: String, password: String): HomeRole

    /** Nomor HP yang terakhir dipakai di HP ini; kosong kalau belum pernah. */
    suspend fun noHpTerakhir(): String

    suspend fun ingatNoHp(noHp: String)

    /** Minta kode OTP untuk masuk (nomor HP harus sudah terdaftar). */
    suspend fun kirimOtpMasuk(noHp: String): OtpTerkirim

    /** Masuk dengan nomor HP + kode OTP, lalu simpan sesinya di HP. @return peran akun. */
    suspend fun masukPakaiOtp(noHp: String, kode: String): HomeRole
}

@Singleton
class ApiAuthRepository @Inject constructor(
    private val api: SempatApi,
    private val sessionStore: SessionStore,
) : AuthRepository {

    override suspend fun kirimOtp(noHp: String): OtpTerkirim {
        val response = api.kirimOtp(noHp)
        return OtpTerkirim(response.kirimUlangDetik, response.kodeDev)
    }

    override suspend fun cekOtp(noHp: String, kode: String): String =
        api.cekOtp(noHp, kode).tokenVerifikasi

    override suspend fun daftar(tokenVerifikasi: String, data: DataDaftar, password: String) {
        val lokasi = requireNotNull(data.lokasi) { "Lokasi belum dipilih" }
        val sesi = api.daftar(
            DaftarRequest(
                tokenVerifikasi = tokenVerifikasi,
                peran = data.peran.name,
                nik = data.ktp.nik,
                nama = data.ktp.nama,
                tanggalLahir = data.ktp.tanggalLahir,
                // Tanpa KTP, kotanya diambil dari titik yang dipilih di peta.
                kabupatenKota = data.ktp.kabupatenKota.ifBlank { lokasi.kota },
                lokasi = LokasiDto(lokasi.latitude, lokasi.longitude, lokasi.alamat, data.patokan),
                password = password,
            ),
        )
        sessionStore.simpan(Sesi(sesi.token, data.peran, sesi.user.nama), data.noHp)
    }

    override suspend fun masuk(noHp: String, password: String): HomeRole =
        simpanSesi(api.masuk(noHp, password), noHp)

    override suspend fun kirimOtpMasuk(noHp: String): OtpTerkirim {
        val response = api.kirimOtpMasuk(noHp)
        return OtpTerkirim(response.kirimUlangDetik, response.kodeDev)
    }

    override suspend fun masukPakaiOtp(noHp: String, kode: String): HomeRole =
        simpanSesi(api.masukPakaiOtp(noHp, kode), noHp)

    override suspend fun noHpTerakhir(): String = sessionStore.noHpTerakhir()

    override suspend fun ingatNoHp(noHp: String) = sessionStore.ingatNoHp(noHp)

    private suspend fun simpanSesi(sesi: SesiResponse, noHp: String): HomeRole {
        val peran = runCatching { HomeRole.valueOf(sesi.user.peran) }.getOrNull()
            ?: throw ApiException("Peran akun tidak dikenal. Hubungi admin.")
        sessionStore.simpan(Sesi(sesi.token, peran, sesi.user.nama), noHp)
        return peran
    }
}
