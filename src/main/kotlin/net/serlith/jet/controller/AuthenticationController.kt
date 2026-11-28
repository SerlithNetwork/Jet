package net.serlith.jet.controller

import net.serlith.jet.security.web.SessionCookies
import net.serlith.jet.service.LoginRateLimiter
import net.serlith.jet.service.ManagersService
import net.serlith.jet.service.TokensService
import net.serlith.jet.service.WebSessionService
import net.serlith.jet.types.management.AuthenticationForm
import net.serlith.jet.types.management.FlareManagerDetails
import net.serlith.jet.types.user.FlareUserDetails
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono

@RestController
@RequestMapping("/api/v1/authentication")
class AuthenticationController (
    private val managers: ManagersService,
    private val tokens: TokensService,
    private val sessions: WebSessionService,
    private val cookies: SessionCookies,
    private val limiter: LoginRateLimiter,
) {

    private val logger = LoggerFactory.getLogger(this.javaClass)

    private val maxCredentialLength = 256

    @PostMapping("/manager/login")
    fun loginManager(
        exchange: ServerWebExchange,

        @RequestBody
        request: AuthenticationForm.Password,
    ): Mono<FlareManagerDetails.View> {
        val address = this.limiter.addressKey(exchange.request.remoteAddress?.address?.hostAddress)
        val target = this.limiter.targetKey("manager", request.username)
        if (this.limiter.isLimited(address, target)) {
            this.logger.info("Rate limited manager login for [{}] at [{}]", request.username, exchange.request.remoteAddress)
            return Mono.error(ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS))
        }

        if (request.username.length > this.maxCredentialLength || request.password.length > this.maxCredentialLength) {
            this.limiter.recordFailure(address, target)
            return Mono.error(ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credentials not valid"))
        }

        return this.managers.authenticate(request.username, request.password)
            .switchIfEmpty(Mono.defer {
                this.logger.info("Failed to authorize manager [{}] at [{}]", request.username, exchange.request.remoteAddress)
                this.limiter.recordFailure(address, target)
                Mono.error(ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credentials not valid"))
            }).flatMap { manager ->
                this.limiter.clear(target)
                this.sessions.create(WebSessionService.Kind.MANAGER, manager.id)
                    .map { value ->
                        this.cookies.issue(exchange.response, WebSessionService.Kind.MANAGER, value)
                        this.logger.info("Manager [{}] logged in at [{}]", manager.username, exchange.request.remoteAddress)
                        manager
                    }
            }
    }

    @PostMapping("/manager/logout")
    fun logoutManager(exchange: ServerWebExchange): Mono<ResponseEntity<Void>> {
        return this.logout(exchange, WebSessionService.Kind.MANAGER)
    }

    @GetMapping("/manager/session")
    fun managerSession(exchange: ServerWebExchange): Mono<FlareManagerDetails.View> {
        return this.sessions.resolve(WebSessionService.Kind.MANAGER, this.cookies.read(exchange.request, WebSessionService.Kind.MANAGER))
            .ofType(WebSessionService.Principal.Manager::class.java)
            .map { principal -> principal.manager }
            .switchIfEmpty(Mono.error(ResponseStatusException(HttpStatus.UNAUTHORIZED)))
    }

    @PostMapping("/user/login")
    fun loginUser(
        exchange: ServerWebExchange,

        @RequestBody
        request: AuthenticationForm.UserToken,
    ): Mono<FlareUserDetails.View> {
        val token = request.token.trim()
        val address = this.limiter.addressKey(exchange.request.remoteAddress?.address?.hostAddress)
        val target = this.limiter.targetKey("user", token.substringBefore('.'))
        if (this.limiter.isLimited(address, target)) {
            this.logger.info("Rate limited user login at [{}]", exchange.request.remoteAddress)
            return Mono.error(ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS))
        }

        if (token.length > this.maxCredentialLength) {
            this.limiter.recordFailure(address, target)
            return Mono.error(ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token not valid"))
        }

        return this.tokens.fetchUser(token)
            .switchIfEmpty(Mono.defer {
                this.logger.info("Failed to authorize user token at [{}]", exchange.request.remoteAddress)
                this.limiter.recordFailure(address, target)
                Mono.error(ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token not valid"))
            }).flatMap { user ->
                this.limiter.clear(target)
                if (!user.canManage) {
                    return@flatMap Mono.error(ResponseStatusException(HttpStatus.FORBIDDEN, "This token cannot manage profiles"))
                }
                this.sessions.create(WebSessionService.Kind.USER, user.id)
                    .map { value ->
                        this.cookies.issue(exchange.response, WebSessionService.Kind.USER, value)
                        this.logger.info("User [{}] logged in at [{}]", user.name, exchange.request.remoteAddress)
                        user
                    }
            }
    }

    @PostMapping("/user/logout")
    fun logoutUser(exchange: ServerWebExchange): Mono<ResponseEntity<Void>> {
        return this.logout(exchange, WebSessionService.Kind.USER)
    }

    @GetMapping("/user/session")
    fun userSession(exchange: ServerWebExchange): Mono<FlareUserDetails.View> {
        return this.sessions.resolve(WebSessionService.Kind.USER, this.cookies.read(exchange.request, WebSessionService.Kind.USER))
            .ofType(WebSessionService.Principal.User::class.java)
            .map { principal -> principal.user }
            .switchIfEmpty(Mono.error(ResponseStatusException(HttpStatus.UNAUTHORIZED)))
    }

    private fun logout(exchange: ServerWebExchange, kind: WebSessionService.Kind): Mono<ResponseEntity<Void>> {
        return this.sessions.revoke(kind, this.cookies.read(exchange.request, kind))
            .onErrorResume { e ->
                this.logger.warn("Failed to revoke {} session: {}", kind, e.message)
                Mono.just(0)
            }.map {
                this.cookies.clear(exchange.response, kind)
                ResponseEntity.noContent().build()
            }
    }

}
