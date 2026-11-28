package net.serlith.jet.security.web

import net.serlith.jet.service.WebSessionService
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.ResponseCookie
import org.springframework.http.server.reactive.ServerHttpRequest
import org.springframework.http.server.reactive.ServerHttpResponse
import org.springframework.stereotype.Component
import java.time.Duration

@Component
class SessionCookies(
    private val sessions: WebSessionService,

    @param:Value($$"${jet.session.cookie.secure}")
    private val secure: Boolean,

    @Value($$"${jet.session.cookie.same-site}")
    sameSite: String,

    @Value($$"${jet.session.cookie.domain}")
    domain: String,
) {

    private val sameSite: String = when (sameSite.trim().lowercase()) {
        "strict" -> "Strict"
        "lax" -> "Lax"
        "none" -> "None"
        else -> throw IllegalArgumentException("jet.session.cookie.same-site must be Strict, Lax or None, got '$sameSite'")
    }

    private val domain: String? = domain.trim().ifEmpty { null }

    fun read(request: ServerHttpRequest, kind: WebSessionService.Kind): String? {
        return request.cookies.getFirst(kind.cookieName)?.value?.takeIf { it.isNotBlank() }
    }

    fun issue(response: ServerHttpResponse, kind: WebSessionService.Kind, value: String) {
        response.addCookie(this.build(kind, value, this.sessions.absoluteLifetime))
    }

    fun clear(response: ServerHttpResponse, kind: WebSessionService.Kind) {
        response.addCookie(this.build(kind, "", Duration.ZERO))
    }

    private fun build(kind: WebSessionService.Kind, value: String, maxAge: Duration): ResponseCookie {
        return ResponseCookie.from(kind.cookieName, value)
            .httpOnly(true)
            .path("/")
            .maxAge(maxAge)
            .secure(this.secure)
            .sameSite(this.sameSite)
            .domain(this.domain)
            .build()
    }

}
