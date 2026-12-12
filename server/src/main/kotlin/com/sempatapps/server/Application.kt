package com.sempatapps.server

import com.sempatapps.server.ai.CekPangan
import com.sempatapps.server.auth.ApiException
import com.sempatapps.server.auth.AuthService
import com.sempatapps.server.auth.CekOtpRequest
import com.sempatapps.server.auth.DaftarRequest
import com.sempatapps.server.auth.ErrorResponse
import com.sempatapps.server.auth.Fonnte
import com.sempatapps.server.auth.AUTH_SESI
import com.sempatapps.server.auth.KirimOtpRequest
import com.sempatapps.server.auth.LokasiDto
import com.sempatapps.server.auth.MasukRequest
import com.sempatapps.server.auth.TokenService
import com.sempatapps.server.auth.pasangAuth
import com.sempatapps.server.auth.pengguna
import com.sempatapps.server.chat.ChatService
import com.sempatapps.server.chat.KirimPesanRequest
import com.sempatapps.server.contoh.DataContoh
import com.sempatapps.server.db.connectDatabase
import com.sempatapps.server.donasi.AjukanRequest
import com.sempatapps.server.donasi.BuatDonasiRequest
import com.sempatapps.server.donasi.DonasiService
import com.sempatapps.server.notifikasi.NotifikasiService
import com.sempatapps.server.profil.ProfilService
import com.sempatapps.server.foto.FotoService
import com.sempatapps.server.push.Fcm
import com.sempatapps.server.push.PerangkatRequest
import com.sempatapps.server.push.PerangkatService
import com.sempatapps.server.push.Push
import com.sempatapps.server.sekitar.KebutuhanDto
import com.sempatapps.server.sekitar.SekitarService
import io.ktor.http.HttpHeaders
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respondFile
import io.ktor.server.routing.delete
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import io.ktor.server.auth.authenticate
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.put
import org.jetbrains.exposed.sql.Database
import java.util.UUID
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json

fun main() {
    val config = Config.fromEnv()
    val db = connectDatabase(config.dbUrl, config.dbUser, config.dbPassword)
    val tokens = TokenService(config.jwtSecret)
    val fonnte = config.fonnteToken?.let { Fonnte(it) }
    if (fonnte == null && !config.otpDevMode) {
        println("PERINGATAN: FONNTE_TOKEN kosong dan OTP_DEV_MODE=false, jadi kode OTP tidak sampai ke pengguna.")
    }
    val auth = AuthService(db, tokens, config.nikSecret, config.otpDevMode, fonnte?.let { it::kirim })

    config.firebaseServiceAccount?.let { isi ->
        runCatching { Fcm.dariServiceAccount(db, isi) }
            .onSuccess { Push.pengirim = it }
            // Isi pesan errornya bisa memuat potongan kunci, jadi yang dicetak jenisnya saja.
            .onFailure { println("PERINGATAN: FIREBASE_SERVICE_ACCOUNT tidak bisa dibaca (${it.javaClass.simpleName}), push dimatikan.") }
    }
    val fotoDir = File(config.fotoDir)
    if (config.dataContoh) DataContoh(db, FotoService(fotoDir), config.contohPassword).jaga()

    embeddedServer(Netty, port = config.port, host = "0.0.0.0") {
        module(Layanan.buat(db, tokens, auth, fotoDir, CekPangan(config.geminiApiKey)))
    }.start(wait = true)
}

/** Semua service yang dipakai route. Test membuat versi sendiri dengan database H2. */
class Layanan(
    val tokens: TokenService,
    val auth: AuthService,
    val profil: ProfilService,
    val donasi: DonasiService,
    val notifikasi: NotifikasiService,
    val foto: FotoService,
    val chat: ChatService,
    val sekitar: SekitarService,
    val perangkat: PerangkatService,
    val cekPangan: CekPangan,
) {
    companion object {
        fun buat(
            db: Database,
            tokens: TokenService,
            auth: AuthService,
            fotoDir: File = File(System.getProperty("java.io.tmpdir"), "sempat-foto"),
            cekPangan: CekPangan = CekPangan(kunci = null),
        ) = Layanan(
            tokens, auth, ProfilService(db), DonasiService(db), NotifikasiService(db), FotoService(fotoDir),
            ChatService(db), SekitarService(db), PerangkatService(db), cekPangan,
        )
    }
}

fun Application.module(layanan: Layanan) {
    val auth = layanan.auth
    pasangAuth(layanan.tokens)
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    install(CallLogging)
    install(StatusPages) {
        exception<ApiException> { call, e ->
            call.respond(HttpStatusCode.fromValue(e.status), ErrorResponse(e.message))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Data yang dikirim tidak lengkap"))
        }
        exception<Throwable> { call, e ->
            call.application.environment.log.error("Error tak terduga", e)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Terjadi kesalahan di server"))
        }
    }

    routing {
        get("/health") { call.respondText("ok") }

        // Foto boleh dibuka tanpa token: nama file acak (UUID), jadi tidak bisa ditebak.
        get("/foto/{nama}") {
            val file = layanan.foto.file(call.parameters["nama"].orEmpty())
                ?: throw ApiException(404, "Foto tidak ditemukan")
            // Nama file tidak pernah dipakai ulang, jadi aman di-cache lama oleh HP.
            call.response.header(HttpHeaders.CacheControl, "public, max-age=31536000, immutable")
            call.respondFile(file)
        }

        route("/auth") {
            post("/otp/kirim") {
                call.respond(auth.kirimOtp(call.receive<KirimOtpRequest>()))
            }
            post("/otp/cek") {
                call.respond(auth.cekOtp(call.receive<CekOtpRequest>()))
            }
            post("/daftar") {
                call.respond(HttpStatusCode.Created, auth.daftar(call.receive<DaftarRequest>()))
            }
            post("/masuk") {
                call.respond(auth.masuk(call.receive<MasukRequest>()))
            }
            // Masuk pakai kode OTP (kalau lupa password)
            post("/masuk/otp/kirim") {
                call.respond(auth.kirimOtpMasuk(call.receive<KirimOtpRequest>()))
            }
            post("/masuk/otp") {
                call.respond(auth.masukPakaiOtp(call.receive<CekOtpRequest>()))
            }
        }

        // Semua route di bawah wajib header Authorization: Bearer <token sesi>
        authenticate(AUTH_SESI) {
            route("/me") {
                get { call.respond(layanan.profil.ambil(call.pengguna().id)) }
                put("/lokasi") {
                    call.respond(layanan.profil.ubahLokasi(call.pengguna().id, call.receive<LokasiDto>()))
                }
                // Body = isi file gambar mentah (Content-Type image/jpeg|png|webp), maks 3 MB.
                put("/foto") {
                    call.respond(layanan.profil.gantiFoto(call.pengguna().id, call.terimaFoto(), layanan.foto))
                }
                delete("/foto") {
                    call.respond(layanan.profil.hapusFoto(call.pengguna().id, layanan.foto))
                }
                // Token Firebase HP ini, untuk push notification. Dihapus waktu keluar akun.
                put("/perangkat") {
                    layanan.perangkat.daftarkan(call.pengguna().id, call.receive<PerangkatRequest>().token)
                    call.respond(HttpStatusCode.NoContent)
                }
                delete("/perangkat") {
                    layanan.perangkat.hapus(call.pengguna().id, call.receive<PerangkatRequest>().token)
                    call.respond(HttpStatusCode.NoContent)
                }
                // Penerima: "saya sedang butuh pangan". 204 = belum pernah diisi.
                get("/kebutuhan") {
                    val isi = layanan.sekitar.kebutuhan(call.pengguna().id)
                    if (isi == null) call.respond(HttpStatusCode.NoContent) else call.respond(isi)
                }
                put("/kebutuhan") {
                    call.respond(layanan.sekitar.ubahKebutuhan(call.pengguna(), call.receive<KebutuhanDto>()))
                }
            }

            // Orang di sekitar untuk peta: nama, foto profil, jarak, dan titik perkiraan.
            get("/sekitar") {
                val q = call.request.queryParameters
                val radius = q["radiusKm"]?.toDoubleOrNull()?.coerceIn(0.5, 25.0) ?: 5.0
                call.respond(layanan.sekitar.orang(call.pengguna(), q["lat"]?.toDoubleOrNull(), q["lng"]?.toDoubleOrNull(), radius))
            }

            // Saran AI dari foto pangan. Body = isi foto mentah, ?nama= dan ?kategori= membantu AI.
            post("/ai/cek-pangan") {
                val p = call.pengguna()
                p.wajibDonatur()
                val foto = call.terimaFoto()
                val jenis = when (FotoService.jenis(foto)) {
                    "jpg" -> "image/jpeg"
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    else -> throw ApiException(415, "Format foto harus JPG, PNG, atau WEBP")
                }
                val q = call.request.queryParameters
                // Menunggu Gemini bisa belasan detik, jadi jangan di thread yang melayani request lain.
                call.respond(
                    withContext(Dispatchers.IO) {
                        layanan.cekPangan.cek(p.id, foto, jenis, q["nama"].orEmpty(), q["kategori"].orEmpty())
                    },
                )
            }

            // Chat donatur dan penerima. {id} = id pengajuan yang sudah disetujui.
            route("/chat") {
                get { call.respond(layanan.chat.daftar(call.pengguna())) }
                get("/{id}") { call.respond(layanan.chat.buka(call.pengguna(), call.idParam())) }
                post("/{id}") {
                    call.respond(
                        HttpStatusCode.Created,
                        layanan.chat.kirim(call.pengguna(), call.idParam(), call.receive<KirimPesanRequest>().isi),
                    )
                }
            }

            // Unggah foto umum (foto pangan donasi, bukti pengajuan). Balasan: {"url": "/foto/<uuid>.jpg"},
            // lalu url itu dikirim di BuatDonasiRequest.fotoUrl / AjukanRequest.buktiUrl.
            post("/foto") {
                call.respond(HttpStatusCode.Created, FotoTersimpan(layanan.foto.simpan(call.terimaFoto())))
            }

            route("/donasi") {
                // Penerima: pangan terdekat. ?lat=&lng= opsional (default lokasi profil), ?radiusKm= default 25.
                get {
                    val q = call.request.queryParameters
                    val radius = q["radiusKm"]?.toDoubleOrNull()?.coerceIn(0.1, 200.0) ?: 25.0
                    call.respond(
                        layanan.donasi.terdekat(call.pengguna(), q["lat"]?.toDoubleOrNull(), q["lng"]?.toDoubleOrNull(), radius),
                    )
                }
                post {
                    call.respond(HttpStatusCode.Created, layanan.donasi.buat(call.pengguna(), call.receive<BuatDonasiRequest>()))
                }
                // Donatur: donasi miliknya, ?status=TERSEDIA|DIPROSES|SELESAI|DIBATALKAN
                get("/saya") {
                    val status = call.request.queryParameters["status"]?.uppercase()
                    if (status != null && status !in DonasiService.STATUS_DONASI) throw ApiException(400, "Status tidak dikenal")
                    call.respond(layanan.donasi.milikSaya(call.pengguna(), status))
                }
                get("/saya/ringkasan") { call.respond(layanan.donasi.ringkasan(call.pengguna())) }
                get("/{id}") { call.respond(layanan.donasi.detail(call.pengguna(), call.idParam())) }
                post("/{id}/batal") { call.respond(layanan.donasi.batalkanDonasi(call.pengguna(), call.idParam())) }
                get("/{id}/pengajuan") {
                    call.respond(layanan.donasi.pengajuanUntukDonasi(call.pengguna(), call.idParam()))
                }
                post("/{id}/pengajuan") {
                    call.respond(
                        HttpStatusCode.Created,
                        layanan.donasi.ajukan(call.pengguna(), call.idParam(), call.receive<AjukanRequest>()),
                    )
                }
            }

            route("/pengajuan") {
                get("/saya") { call.respond(layanan.donasi.pengajuanSaya(call.pengguna())) }
                get("/{id}") { call.respond(layanan.donasi.pengajuan(call.pengguna(), call.idParam())) }
                post("/{id}/setujui") { call.respond(layanan.donasi.setujui(call.pengguna(), call.idParam())) }
                post("/{id}/tolak") { call.respond(layanan.donasi.tolak(call.pengguna(), call.idParam())) }
                post("/{id}/diterima") { call.respond(layanan.donasi.konfirmasiDiterima(call.pengguna(), call.idParam())) }
                post("/{id}/batal") { call.respond(layanan.donasi.batalkanPengajuan(call.pengguna(), call.idParam())) }
            }

            route("/notifikasi") {
                get { call.respond(layanan.notifikasi.daftar(call.pengguna().id)) }
                post("/{id}/baca") {
                    layanan.notifikasi.tandaiDibaca(call.pengguna().id, call.idParam())
                    call.respond(HttpStatusCode.NoContent)
                }
            }
        }
    }
}

@Serializable
data class FotoTersimpan(val url: String)

/** Baca body gambar dengan batas ukuran, supaya upload raksasa tidak menghabiskan memori server. */
private suspend fun RoutingCall.terimaFoto(): ByteArray {
    val panjang = request.contentLength()
    if (panjang != null && panjang > FotoService.MAKS_BYTE) throw ApiException(413, "Ukuran foto maksimal 3 MB")
    val isi = receiveChannel().readRemaining(FotoService.MAKS_BYTE.toLong() + 1).readByteArray()
    if (isi.size > FotoService.MAKS_BYTE) throw ApiException(413, "Ukuran foto maksimal 3 MB")
    return isi
}

private fun RoutingCall.idParam(): UUID =
    parameters["id"]?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        ?: throw ApiException(404, "Data tidak ditemukan")
