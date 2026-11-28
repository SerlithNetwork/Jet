package net.serlith.jet.manager

import net.serlith.jet.security.authentication.FlareManagerAuthenticationToken
import net.serlith.jet.security.authentication.FlareUserAuthenticationToken
import net.serlith.jet.security.authentication.SessionCookieAuthenticationToken
import net.serlith.jet.service.WebSessionService
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.ReactiveAuthenticationManager
import org.springframework.security.core.Authentication
import reactor.core.publisher.Mono

class SessionAuthenticationManager(
    private val kind: WebSessionService.Kind,
    private val sessions: WebSessionService,
) : ReactiveAuthenticationManager {

    override fun authenticate(authentication: Authentication): Mono<Authentication> {
        if (authentication !is SessionCookieAuthenticationToken || authentication.kind != this.kind) {
            return Mono.empty()
        }

        return this.sessions.resolve(this.kind, authentication.credentials)
            .map { principal ->
                when (principal) {
                    is WebSessionService.Principal.Manager -> FlareManagerAuthenticationToken(principal.manager, listOf())
                    is WebSessionService.Principal.User -> FlareUserAuthenticationToken(principal.user, "")
                } as Authentication
            }.switchIfEmpty(Mono.error(BadCredentialsException("Invalid session")))
    }

}
