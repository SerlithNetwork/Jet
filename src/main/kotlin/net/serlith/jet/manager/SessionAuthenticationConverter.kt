package net.serlith.jet.manager

import net.serlith.jet.security.authentication.SessionCookieAuthenticationToken
import net.serlith.jet.security.web.SessionCookies
import net.serlith.jet.service.WebSessionService
import org.springframework.security.core.Authentication
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono

class SessionAuthenticationConverter(
    private val kind: WebSessionService.Kind,
    private val cookies: SessionCookies,
) : ServerAuthenticationConverter {

    override fun convert(exchange: ServerWebExchange): Mono<Authentication> {
        val value = this.cookies.read(exchange.request, this.kind) ?: return Mono.empty()
        return Mono.just(SessionCookieAuthenticationToken(this.kind, value))
    }

}
