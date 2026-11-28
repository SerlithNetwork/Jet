package net.serlith.jet.security.web

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.server.reactive.ServerHttpRequest
import org.springframework.stereotype.Component
import java.net.URI

@Component
class AllowedOrigins(
    @Value($$"${jet.cors.allowed-origins:}")
    raw: String,
) {

    private val logger = LoggerFactory.getLogger(this.javaClass)

    val origins: List<String> = raw.split(",")
        .map { it.trim().trimEnd('/').lowercase() }
        .filter { it.isNotEmpty() }
        .filter { origin ->
            if (origin == "*") {
                this.logger.warn("Ignoring '*' in jet.cors.allowed-origins: wildcard origins cannot be used with credentials")
                return@filter false
            }
            true
        }
        .distinct()

    fun isAllowed(origin: String): Boolean {
        return origin.trim().trimEnd('/').lowercase() in this.origins
    }

    fun isSameOrigin(request: ServerHttpRequest, origin: String): Boolean {
        val originAuthority = authorityOf(origin) ?: return false
        val hosts = listOfNotNull(
            request.headers.getFirst("X-Forwarded-Host")?.split(",")?.firstOrNull(),
            request.headers.getFirst(HttpHeaders.HOST),
        )
        return hosts.any { host -> normaliseAuthority(host) == originAuthority }
    }

    private fun authorityOf(origin: String): String? {
        val uri = runCatching { URI(origin.trim()) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        val port = if (uri.port == -1) "" else ":${uri.port}"
        return normaliseAuthority(host + port)
    }

    private fun normaliseAuthority(authority: String): String {
        return authority.trim().lowercase()
            .removeSuffix(":80")
            .removeSuffix(":443")
    }

}
