package com.sempatapps.server.auth

import java.time.Instant
import io.ktor.util.AttributeKey
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import java.util.UUID

const val AUTH_SESI = "sesi"

/** Pengguna yang sedang login, diambil dari token sesi (header Authorization: Bearer ...). */
data class Pengguna(val id: UUID, val peran: String) {
    val donatur get() = peran == "DONOR"
    val penerima get() = peran == "RECIPIENT"

    fun wajibDonatur() {
        if (!donatur) throw ApiException(403, "Fitur ini hanya untuk donatur")
    }

    fun wajibPenerima() {
        if (!penerima) throw ApiException(403, "Fitur ini hanya untuk penerima")
    }
}

const val AUTH_ADMIN = "admin"

private val SEBAB_DITOLAK = AttributeKey<String>("sebab-sesi-ditolak")

/** @param sebabDitolak null = boleh lanjut; selain itu pesan kenapa sesinya tidak berlaku (lihat AuthService). */
fun Application.pasangAuth(tokens: TokenService, sebabDitolak: (id: UUID, dibuat: Instant?) -> String?) {
    install(Authentication) {
        jwt(AUTH_SESI) {
            verifier(tokens.verifier)
            validate { cred ->
                val p = cred.payload
                val id = runCatching { UUID.fromString(p.subject) }.getOrNull()
                if (p.getClaim("tujuan").asString() != "sesi" || id == null) return@validate null
                // Tokennya berlaku 90 hari, jadi akun yang diblokir atau dihapus harus dicek tiap kali.
                val sebab = sebabDitolak(id, p.issuedAtAsInstant)
                if (sebab != null) attributes.put(SEBAB_DITOLAK, sebab)
                if (sebab == null) JWTPrincipal(p) else null
            }
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse(call.attributes.getOrNull(SEBAB_DITOLAK) ?: "Sesi berakhir. Silakan masuk lagi."))
            }
        }
        jwt(AUTH_ADMIN) {
            verifier(tokens.verifier)
            validate { cred -> if (cred.payload.getClaim("tujuan").asString() == "admin") JWTPrincipal(cred.payload) else null }
            challenge { _, _ -> call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Masuk dulu sebagai pengelola.")) }
        }
    }
}

fun ApplicationCall.pengguna(): Pengguna {
    val p = principal<JWTPrincipal>() ?: throw ApiException(401, "Silakan masuk dulu")
    return Pengguna(UUID.fromString(p.payload.subject), p.payload.getClaim("peran").asString())
}
