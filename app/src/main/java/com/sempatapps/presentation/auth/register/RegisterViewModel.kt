package com.sempatapps.presentation.auth.register

import com.sempatapps.domain.model.rapikanNoHp
import com.sempatapps.domain.model.rapikanTanggal
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sempatapps.ai.ktp.DetectedBox
import com.sempatapps.ai.ktp.FotoKtpLoader
import com.sempatapps.ai.ktp.KtpReader
import com.sempatapps.data.location.AlamatGeocoder
import com.sempatapps.data.location.LokasiPengguna
import com.sempatapps.data.remote.ApiException
import com.sempatapps.data.repository.AuthRepository
import com.sempatapps.domain.model.DataDaftar
import com.sempatapps.domain.model.HomeRole
import com.sempatapps.domain.model.KtpData
import com.sempatapps.domain.model.KtpField
import com.sempatapps.domain.model.TitikLokasi
import com.sempatapps.domain.model.kolomKtpSalah
import com.sempatapps.domain.model.noHpValid
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class StatusScan { BELUM, MEMBACA, GAGAL }

data class RegisterUiState(
    val data: DataDaftar = DataDaftar(peran = HomeRole.DONOR),
    val statusScan: StatusScan = StatusScan.BELUM,
    /** true = mengisi sendiri tanpa KTP. NIK dan tanggal lahir tidak ditanyakan. */
    val isiManual: Boolean = false,
    /** Persetujuan harus dicentang sendiri oleh pengguna, jadi awalnya kosong. */
    val setujuKetentuan: Boolean = false,
    val mencariLokasi: Boolean = false,
    val kode: String = "",
    val kodeTerisiOtomatis: Boolean = false,
    /** Waktu (SystemClock.elapsedRealtime) kapan tombol "Kirim Ulang" boleh dipakai lagi. */
    val bisaKirimUlangPada: Long = 0L,
    val tokenVerifikasi: String? = null,
    val sedangProses: Boolean = false,
    val pesanError: String? = null,
    /** Nomor ini ternyata sudah punya akun: tawarkan langsung ke layar Masuk. */
    val nomorSudahTerdaftar: Boolean = false,
    val daftarBerhasil: Boolean = false,
)

/**
 * Dipakai bersama oleh semua layar daftar (di-scope ke RegisterGraph di AppNavGraph),
 * jadi isian tidak hilang waktu pindah langkah.
 */
@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val ktpReader: KtpReader,
    private val fotoLoader: FotoKtpLoader,
    private val authRepository: AuthRepository,
    private val geocoder: AlamatGeocoder,
    private val lokasi: LokasiPengguna,
) : ViewModel() {

    private val _state = MutableStateFlow(RegisterUiState())
    val state = _state.asStateFlow()

    private val data get() = _state.value.data

    fun pilihPeran(peran: HomeRole) = updateData { it.copy(peran = peran) }

    // ---- Foto KTP ----

    fun uriFotoBaru(): Uri = fotoLoader.buatUriBaru()

    /** Dipanggil kamera untuk tiap preview (dari background thread): kolom KTP yang terlihat di bingkai. */
    fun kolomDalamBingkai(frame: Bitmap): List<DetectedBox> = ktpReader.kolomTerlihat(frame)

    fun bacaKtp(uri: Uri, onTerbaca: () -> Unit) {
        _state.update { it.copy(statusScan = StatusScan.MEMBACA) }
        viewModelScope.launch {
            val hasil = try {
                ktpReader.read(fotoLoader.muat(uri))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal baca KTP", e)
                null
            } finally {
                // Sesuai janji di layar: foto KTP tidak disimpan.
                fotoLoader.hapusSemua()
            }

            if (hasil == null || (hasil.nik.isBlank() && hasil.nama.isBlank())) {
                _state.update { it.copy(statusScan = StatusScan.GAGAL) }
            } else {
                _state.update { it.copy(statusScan = StatusScan.BELUM, isiManual = false, data = it.data.copy(ktp = hasil)) }
                onTerbaca()
            }
        }
    }

    fun fotoDibatalkan() {
        fotoLoader.hapusSemua()
        _state.update { it.copy(statusScan = if (it.statusScan == StatusScan.MEMBACA) StatusScan.BELUM else it.statusScan) }
    }

    fun isiDataSendiri() {
        _state.update {
            it.copy(
                statusScan = StatusScan.BELUM,
                isiManual = true,
                data = it.data.copy(ktp = KtpData(nama = it.data.ktp.nama, kabupatenKota = it.data.ktp.kabupatenKota)),
            )
        }
    }

    // ---- Hasil Baca KTP ----

    fun ubahNoHp(noHp: String) = updateData { it.copy(noHp = rapikanNoHp(noHp)) }

    fun ubahKtp(field: KtpField, nilai: String) = updateData {
        val ktp = it.ktp
        it.copy(
            ktp = when (field) {
                KtpField.NIK -> ktp.copy(nik = nilai.filter(Char::isDigit).take(16))
                KtpField.NAMA -> ktp.copy(nama = if (_state.value.isiManual) nilai.take(100) else nilai.uppercase())
                KtpField.TANGGAL_LAHIR -> ktp.copy(tanggalLahir = rapikanTanggal(nilai))
                KtpField.KABUPATEN_KOTA -> ktp.copy(kabupatenKota = nilai.uppercase())
                KtpField.ALAMAT -> ktp.copy(alamat = nilai.uppercase().take(120))
            },
        )
    }

    /** Kolom yang isinya belum valid. Kosong = boleh lanjut. */
    fun kolomSalah(): Set<KtpField> = kolomKtpSalah(data.ktp, tanpaKtp = _state.value.isiManual)

    fun noHpValid(): Boolean = noHpValid(data.noHp)

    // ---- Lokasi ----

    fun pilihLokasi(titik: TitikLokasi) = updateData { it.copy(lokasi = titik) }

    fun gpsMati(): Boolean = lokasi.adaIzin() && !lokasi.gpsNyala()

    /** Isi lokasi dari posisi HP sekarang. [boleh] = pengguna mengizinkan lokasi. */
    fun pakaiLokasiSekarang(boleh: Boolean) {
        if (!boleh) {
            _state.update { it.copy(pesanError = "Lokasi belum diizinkan. Kamu tetap bisa memilih sendiri di peta.") }
            return
        }
        cariLokasi(gagal = "Lokasimu belum ketemu. Coba lagi di dekat jendela, atau pilih sendiri di peta.") {
            lokasi.sekarang()?.let { titik ->
                val alamat = geocoder.alamatDari(titik.latitude, titik.longitude)
                TitikLokasi(titik.latitude, titik.longitude, alamat?.teks ?: "Titik di peta", alamat?.kota.orEmpty())
            }
        }
    }

    /** Isi lokasi dari alamat yang tertulis di KTP. */
    fun pakaiAlamatKtp() = cariLokasi(gagal = "Alamat KTP tidak ketemu di peta. Pilih sendiri di peta, ya.") {
        geocoder.cari(alamatKtpLengkap())?.let { titik ->
            val tertulis = listOf(data.ktp.alamat, data.ktp.kelurahan, data.ktp.kecamatan, data.ktp.kabupatenKota).filter { it.isNotBlank() }.joinToString(", ")
            TitikLokasi(titik.latitude, titik.longitude, hurufJudul(tertulis), data.ktp.kabupatenKota)
        }
    }

    private fun cariLokasi(gagal: String, cari: suspend () -> TitikLokasi?) {
        if (_state.value.mencariLokasi) return
        _state.update { it.copy(mencariLokasi = true, pesanError = null) }
        viewModelScope.launch {
            val titik = cari()
            if (titik != null) pilihLokasi(titik)
            _state.update { it.copy(mencariLokasi = false, pesanError = if (titik == null) gagal else null) }
        }
    }

    private fun hurufJudul(teks: String) =
        teks.lowercase().split(" ").joinToString(" ") { kata -> kata.replaceFirstChar { it.uppercase() } }

    /** Alamat dari KTP digabung kelurahan, kecamatan, dan kota, mis. "JL SETIA BUDI NO 5, KEL X, KEC Y, KOTA MEDAN". */
    private fun alamatKtpLengkap(): String {
        val ktp = data.ktp
        return listOf(ktp.alamat, ktp.kelurahan, ktp.kecamatan, ktp.kabupatenKota)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(", ") + if (ktp.alamat.isNotBlank()) ", Indonesia" else ""
    }

    fun ubahPatokan(patokan: String) = updateData { it.copy(patokan = patokan.take(255)) }

    fun ubahSetuju(setuju: Boolean) = _state.update { it.copy(setujuKetentuan = setuju) }

    /** Tombol "Buat Akun": minta kode OTP, lalu lanjut ke layar Kode Verifikasi. */
    fun buatAkun(onKodeTerkirim: () -> Unit) = proses {
        _state.update { it.copy(nomorSudahTerdaftar = false) }
        try {
            kirimKode()
        } catch (e: ApiException) {
            if (e.kode == 409) _state.update { it.copy(nomorSudahTerdaftar = true) }
            throw e
        }
        onKodeTerkirim()
    }

    /** Bawa nomornya ke layar Masuk supaya tidak diketik ulang. */
    fun masukPakaiNomorIni(lanjut: () -> Unit) {
        viewModelScope.launch {
            authRepository.ingatNoHp(data.noHp)
            lanjut()
        }
    }

    // ---- Kode Verifikasi ----

    fun ubahKode(kode: String) = _state.update { it.copy(kode = kode.filter(Char::isDigit).take(6), kodeTerisiOtomatis = false, pesanError = null) }

    fun kirimUlang(onTerkirim: () -> Unit) = proses {
        kirimKode()
        onTerkirim()
    }

    fun cekKode(onBenar: () -> Unit) = proses {
        val token = authRepository.cekOtp(data.noHp, _state.value.kode)
        _state.update { it.copy(tokenVerifikasi = token) }
        onBenar()
    }

    private suspend fun kirimKode() {
        val otp = authRepository.kirimOtp(data.noHp)
        _state.update {
            it.copy(
                // Selama server mode uji (OTP_DEV_MODE), kodeDev ikut dikirim dan langsung diisikan.
                // Di produksi kodeDev selalu null, jadi pengguna mengetik kode dari WhatsApp/SMS.
                kode = otp.kodeDev.orEmpty(),
                kodeTerisiOtomatis = otp.kodeDev != null,
                bisaKirimUlangPada = SystemClock.elapsedRealtime() + otp.kirimUlangDetik * 1000L,
            )
        }
    }

    // ---- Buat Password ----

    fun simpanPassword(password: String) = proses {
        val token = _state.value.tokenVerifikasi ?: throw ApiException("Verifikasi nomor HP dulu.")
        authRepository.daftar(token, data, password)
        _state.update { it.copy(daftarBerhasil = true) }
    }

    fun hapusError() = _state.update { it.copy(pesanError = null) }

    /** Jalankan aksi ke server: tampilkan loading, tangkap error jadi pesan di layar. */
    private fun proses(aksi: suspend () -> Unit) {
        if (_state.value.sedangProses) return
        _state.update { it.copy(sedangProses = true, pesanError = null) }
        viewModelScope.launch {
            try {
                aksi()
            } catch (e: ApiException) {
                _state.update { it.copy(pesanError = e.message) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mis. balasan server rusak. Lebih baik tampil pesan daripada aplikasi tertutup sendiri.
                Log.w(TAG, "Gagal proses", e)
                _state.update { it.copy(pesanError = "Terjadi kesalahan. Coba lagi.") }
            } finally {
                _state.update { it.copy(sedangProses = false) }
            }
        }
    }

    private inline fun updateData(crossinline ubah: (DataDaftar) -> DataDaftar) =
        _state.update { it.copy(data = ubah(it.data)) }

    private companion object {
        const val TAG = "RegisterViewModel"
    }
}
