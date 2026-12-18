package net.serlith.jet.controller

import jakarta.validation.Valid
import net.serlith.jet.security.authentication.FlareManagerAuthenticationToken
import net.serlith.jet.service.RedactionService
import net.serlith.jet.types.management.FlareRedactionDetails
import org.slf4j.LoggerFactory
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

@RestController
@RequestMapping("/v1/management/redaction")
class RedactionController (
    private val redaction: RedactionService,
) {

    private final val logger = LoggerFactory.getLogger(this.javaClass)

    @GetMapping
    fun getRedactionRules(
        user: FlareManagerAuthenticationToken,
    ): Flux<FlareRedactionDetails.View> {
        this.logger.info("Manager [${user.principal.username}] is fetching all redaction rules...")
        return this.redaction.fetchRules()
    }

    @PostMapping
    fun createRedactionRule(
        @Valid
        @RequestBody
        request: FlareRedactionDetails.Request,

        user: FlareManagerAuthenticationToken,
    ): Mono<FlareRedactionDetails.View> {
        this.logger.info("Manager [${user.principal.username}] is creating a new redaction rule [${request.pattern}]...")
        return this.redaction.createRule(request)
    }

    @PutMapping("/{id}")
    fun updateRedactionRule(
        @PathVariable
        id: Long,

        @Valid
        @RequestBody
        request: FlareRedactionDetails.Request,

        user: FlareManagerAuthenticationToken,
    ): Mono<FlareRedactionDetails.View> {
        this.logger.info("Manager [${user.principal.username}] is updating redaction rule with id [$id]...")
        return this.redaction.updateRule(id, request)
    }

    @DeleteMapping("/{id}")
    fun deleteRedactionRule(
        @PathVariable
        id: Long,

        user: FlareManagerAuthenticationToken,
    ): Mono<Int> {
        this.logger.info("Manager [${user.principal.username}] is deleting redaction rule with id [$id]...")
        return this.redaction.deleteRule(id)
    }

    @PostMapping("/defaults")
    fun restoreRedactionDefaults(
        user: FlareManagerAuthenticationToken,
    ): Flux<FlareRedactionDetails.View> {
        this.logger.info("Manager [${user.principal.username}] is restoring the default redaction rules...")
        return this.redaction.restoreDefaults()
    }

    @PostMapping("/test")
    fun testRedaction(
        @RequestBody
        request: FlareRedactionDetails.Test,

        user: FlareManagerAuthenticationToken,
    ): Mono<FlareRedactionDetails.Test> {
        this.logger.info("Manager [${user.principal.username}] is testing the redaction rules...")
        return Mono.just(this.redaction.test(request))
    }

}
