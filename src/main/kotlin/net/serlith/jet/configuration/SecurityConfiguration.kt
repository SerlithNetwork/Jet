package net.serlith.jet.configuration

import net.serlith.jet.manager.SessionAuthenticationConverter
import net.serlith.jet.manager.SessionAuthenticationManager
import net.serlith.jet.manager.TokenAuthenticationConverter
import net.serlith.jet.manager.TokenAuthenticationManager
import net.serlith.jet.security.web.AllowedOrigins
import net.serlith.jet.security.web.SessionCookies
import net.serlith.jet.service.WebSessionService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.ReactiveAuthenticationManager
import org.springframework.security.config.web.server.SecurityWebFiltersOrder
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.server.SecurityWebFilterChain
import org.springframework.security.web.server.ServerAuthenticationEntryPoint
import org.springframework.security.web.server.authentication.AuthenticationWebFilter
import org.springframework.security.web.server.authentication.HttpStatusServerEntryPoint
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter
import org.springframework.security.web.server.authentication.ServerAuthenticationEntryPointFailureHandler
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository
import org.springframework.security.web.server.util.matcher.OrServerWebExchangeMatcher
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.reactive.CorsConfigurationSource
import reactor.core.publisher.Mono

@Configuration
class SecurityConfiguration(
    private val origins: AllowedOrigins,
) {

    private val entryPoint: ServerAuthenticationEntryPoint = HttpStatusServerEntryPoint(HttpStatus.UNAUTHORIZED)


    @Bean
    @Primary
    fun fallbackAuthenticationManager(): ReactiveAuthenticationManager {
        return ReactiveAuthenticationManager {
            // Hello, I'm John Spring and I want a primary authentication manager even if I'm not gonna use it
            return@ReactiveAuthenticationManager Mono.error(UnsupportedOperationException("Unsupported Authentication Manager"))
        }
    }

    /**
     * Management API: requires a valid manager session cookie.
     */
    @Bean
    @Order(1)
    fun managementChain(http: ServerHttpSecurity, sessions: WebSessionService, cookies: SessionCookies): SecurityWebFilterChain {
        return this.authenticatedChain(
            http,
            PathPatternParserServerWebExchangeMatcher("/api/v1/management/**"),
            SessionAuthenticationManager(WebSessionService.Kind.MANAGER, sessions),
            SessionAuthenticationConverter(WebSessionService.Kind.MANAGER, cookies),
            this.credentialedCors(listOf("GET", "POST", "PUT", "DELETE", "OPTIONS")),
        )
    }

    /**
     * User profile management from the viewer: requires a valid user session cookie.
     */
    @Bean
    @Order(2)
    fun userChain(http: ServerHttpSecurity, sessions: WebSessionService, cookies: SessionCookies): SecurityWebFilterChain {
        return this.authenticatedChain(
            http,
            PathPatternParserServerWebExchangeMatcher("/api/v1/user/**"),
            SessionAuthenticationManager(WebSessionService.Kind.USER, sessions),
            SessionAuthenticationConverter(WebSessionService.Kind.USER, cookies),
            this.credentialedCors(listOf("GET", "PATCH", "DELETE", "OPTIONS")),
        )
    }

    @Bean
    @Order(3)
    fun profilingChain(http: ServerHttpSecurity, manager: TokenAuthenticationManager, converter: TokenAuthenticationConverter): SecurityWebFilterChain {
        return this.authenticatedChain(
            http,
            PathPatternParserServerWebExchangeMatcher("/api/v1/profiling/**"),
            manager,
            converter,
            this.corsSource(listOf("*"), false, listOf("POST", "GET", "OPTIONS")),
        )
    }

    @Bean
    @Order(4)
    fun authenticationChain(http: ServerHttpSecurity): SecurityWebFilterChain {
        return this.baseChain(
            http,
            PathPatternParserServerWebExchangeMatcher("/api/v1/authentication/**"),
            this.credentialedCors(listOf("GET", "POST", "OPTIONS")),
        ).authorizeExchange { exchange ->
            exchange.anyExchange().permitAll()
        }.build()
    }

    @Bean
    @Order(5)
    fun publicChain(http: ServerHttpSecurity): SecurityWebFilterChain {
        return this.baseChain(
            http,
            OrServerWebExchangeMatcher(
                PathPatternParserServerWebExchangeMatcher("/api/v1/flare/**"),
                PathPatternParserServerWebExchangeMatcher("/api/v1/health/**"),
            ),
            this.credentialedCors(listOf("GET", "OPTIONS")),
        ).authorizeExchange { exchange ->
            exchange.anyExchange().permitAll()
        }.build()
    }

    @Bean
    fun passwordEncoder(): PasswordEncoder {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()
    }


    private fun authenticatedChain(
        http: ServerHttpSecurity,
        matcher: ServerWebExchangeMatcher,
        manager: ReactiveAuthenticationManager,
        converter: ServerAuthenticationConverter,
        cors: CorsConfigurationSource,
    ): SecurityWebFilterChain {
        val filter = AuthenticationWebFilter(manager).apply {
            this.setServerAuthenticationConverter(converter)
            this.setAuthenticationFailureHandler(ServerAuthenticationEntryPointFailureHandler(this@SecurityConfiguration.entryPoint))
            this.setSecurityContextRepository(NoOpServerSecurityContextRepository.getInstance())
        }
        return this.baseChain(http, matcher, cors)
            .authorizeExchange { exchange ->
                exchange.anyExchange().authenticated()
            }.addFilterAt(filter, SecurityWebFiltersOrder.AUTHENTICATION)
            .build()
    }

    private fun baseChain(http: ServerHttpSecurity, matcher: ServerWebExchangeMatcher, cors: CorsConfigurationSource): ServerHttpSecurity {
        return http.securityMatcher(matcher)
            // CSRF is handled by CsrfOriginFilter (Origin header check) instead
            .csrf(ServerHttpSecurity.CsrfSpec::disable)
            .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
            .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
            .logout(ServerHttpSecurity.LogoutSpec::disable)
            .requestCache(ServerHttpSecurity.RequestCacheSpec::disable)
            .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
            .exceptionHandling { spec -> spec.authenticationEntryPoint(this.entryPoint) }
            .cors { spec -> spec.configurationSource(cors) }
    }

    private fun credentialedCors(methods: List<String>): CorsConfigurationSource {
        return this.corsSource(this.origins.origins, this.origins.origins.isNotEmpty(), methods)
    }

    private fun corsSource(allowedOrigins: List<String>, credentials: Boolean, methods: List<String>): CorsConfigurationSource {
        val config = CorsConfiguration().apply {
            this.allowedOrigins = allowedOrigins
            this.allowedMethods = methods
            this.allowedHeaders = listOf("*")
            this.allowCredentials = credentials
            this.maxAge = 3600
        }
        return CorsConfigurationSource { exchange ->
            // Requests reaching Jet through the viewer's reverse proxy are same-origin, even though the scheme Jet
            // sees (http behind the proxy) differs from the browser's: skip CORS processing for them entirely.
            val origin = exchange.request.headers.getFirst(HttpHeaders.ORIGIN)
            if (origin != null && this.origins.isSameOrigin(exchange.request, origin)) {
                return@CorsConfigurationSource null
            }
            config
        }
    }

}
