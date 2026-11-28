package net.serlith.jet.security.web

import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.server.ServerWebExchange
import org.springframework.web.server.WebFilter
import org.springframework.web.server.WebFilterChain
import reactor.core.publisher.Mono

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
class CsrfOriginFilter(
    private val origins: AllowedOrigins,
) : WebFilter {

    companion object {
        private val PROTECTED_PREFIXES = listOf(
            "/api/v1/authentication",
            "/api/v1/management",
            "/api/v1/user",
        )
        private val SAFE_METHODS = setOf(HttpMethod.GET, HttpMethod.HEAD, HttpMethod.OPTIONS)
    }

    private val logger = LoggerFactory.getLogger(this.javaClass)

    override fun filter(exchange: ServerWebExchange, chain: WebFilterChain): Mono<Void> {
        val request = exchange.request
        if (request.method in SAFE_METHODS) {
            return chain.filter(exchange)
        }

        val path = request.path.pathWithinApplication().value()
        val isProtected = PROTECTED_PREFIXES.any { prefix -> path == prefix || path.startsWith("$prefix/") }
        if (!isProtected) {
            return chain.filter(exchange)
        }

        val origin = request.headers.getFirst(HttpHeaders.ORIGIN) ?: return chain.filter(exchange)
        if (this.origins.isSameOrigin(request, origin) || this.origins.isAllowed(origin)) {
            return chain.filter(exchange)
        }

        this.logger.info("Rejected cross-origin {} {} from origin [{}] at [{}]", request.method, path, origin, request.remoteAddress)
        exchange.response.statusCode = HttpStatus.FORBIDDEN
        return exchange.response.setComplete()
    }

}
