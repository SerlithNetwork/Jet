package net.serlith.jet.service

import io.r2dbc.spi.R2dbcException
import net.serlith.jet.schema.Tables
import net.serlith.jet.types.management.FlareRedactionDetails
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.InitializingBean
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

@Service
class RedactionService (
    private val dsl: DSLContext,
) : InitializingBean {

    companion object {
        const val SEEDED_KEY = "redaction_seeded"

        private const val UNIQUE_VIOLATION = "23505"
    }

    private final val logger = LoggerFactory.getLogger(this.javaClass)

    @Volatile
    private var rules: List<Regex> = listOf()

    override fun afterPropertiesSet() {
        this.seedDefaults()
        this.reload().block()
    }

    private fun seedDefaults() {
        val seeded = Mono.from(
            this.dsl.selectCount()
                .from(Tables.FLARE_META)
                .where(Tables.FLARE_META.K.eq(SEEDED_KEY))
        ).map { record -> record.value1() }.block() ?: 0
        if (seeded > 0) {
            return
        }

        this.logger.info("Seeding {} default redaction rules...", RedactionScanner.DEFAULTS.size)
        // Wait for completion, not for the first element: the transaction commits after its result is emitted
        Flux.from(
            this.dsl.transactionPublisher { trx ->
                val ctx = trx.dsl()
                var insert = ctx.insertInto(Tables.FLARE_REDACTION_RULE, Tables.FLARE_REDACTION_RULE.PATTERN)
                    .values(RedactionScanner.DEFAULTS.first())
                for (pattern in RedactionScanner.DEFAULTS.drop(1)) {
                    insert = insert.values(pattern)
                }
                Mono.from(insert.onConflictDoNothing())
                    .then(Mono.from(
                        ctx.insertInto(Tables.FLARE_META, Tables.FLARE_META.K, Tables.FLARE_META.V)
                            .values(SEEDED_KEY, "1")
                            .onConflictDoNothing()
                    ))
            }
        ).blockLast()
    }

    fun reload(): Mono<Int> {
        return Flux.from(
            this.dsl.select(Tables.FLARE_REDACTION_RULE.PATTERN)
                .from(Tables.FLARE_REDACTION_RULE)
        ).map { record -> RedactionScanner.compile(record.value1()) }
            .collectList()
            .map { compiled ->
                this.rules = compiled
                this.logger.info("Loaded {} redaction rules", compiled.size)
                compiled.size
            }
    }

    final fun sanitize(str: String): String {
        return RedactionScanner.sanitize(str, this.rules)
    }

    fun test(request: FlareRedactionDetails.Test): FlareRedactionDetails.Test {
        return FlareRedactionDetails.Test(this.sanitize(request.content))
    }

    fun fetchRules(): Flux<FlareRedactionDetails.View> {
        return Flux.from(
            this.dsl.selectFrom(Tables.FLARE_REDACTION_RULE)
                .orderBy(Tables.FLARE_REDACTION_RULE.ID)
        ).map(FlareRedactionDetails.View::fromRecord)
    }

    fun createRule(request: FlareRedactionDetails.Request): Mono<FlareRedactionDetails.View> {
        return this.validated(request.pattern)
            .flatMap { pattern ->
                this.ensureUnique(pattern, null).then(
                    Mono.from(
                        this.dsl.insertInto(Tables.FLARE_REDACTION_RULE)
                            .set(Tables.FLARE_REDACTION_RULE.PATTERN, pattern)
                            .returning()
                    )
                )
            }.onErrorMap(this::isUniqueViolation) { this.conflict() }
            .map(FlareRedactionDetails.View::fromRecord)
            .flatMap { view -> this.reload().thenReturn(view) }
    }

    fun updateRule(id: Long, request: FlareRedactionDetails.Request): Mono<FlareRedactionDetails.View> {
        return this.validated(request.pattern)
            .flatMap { pattern ->
                this.ensureUnique(pattern, id).then(
                    Mono.from(
                        this.dsl.update(Tables.FLARE_REDACTION_RULE)
                            .set(Tables.FLARE_REDACTION_RULE.PATTERN, pattern)
                            .where(Tables.FLARE_REDACTION_RULE.ID.eq(id))
                            .returning()
                    )
                )
            }.onErrorMap(this::isUniqueViolation) { this.conflict() }
            .switchIfEmpty(Mono.error(ResponseStatusException(HttpStatus.NOT_FOUND)))
            .map(FlareRedactionDetails.View::fromRecord)
            .flatMap { view -> this.reload().thenReturn(view) }
    }

    fun deleteRule(id: Long): Mono<Int> {
        return Mono.from(
            this.dsl.deleteFrom(Tables.FLARE_REDACTION_RULE)
                .where(Tables.FLARE_REDACTION_RULE.ID.eq(id))
        ).flatMap { deleted -> this.reload().thenReturn(deleted) }
    }

    /**
     * Re-adds the default rules that are missing (compared case-insensitively) and never touches existing ones.
     */
    fun restoreDefaults(): Flux<FlareRedactionDetails.View> {
        return Flux.from(
            this.dsl.select(Tables.FLARE_REDACTION_RULE.PATTERN)
                .from(Tables.FLARE_REDACTION_RULE)
        ).map { record -> record.value1().lowercase() }
            .collectList()
            .flatMapMany { existing ->
                val missing = RedactionScanner.DEFAULTS.filter { pattern -> pattern.lowercase() !in existing }
                if (missing.isEmpty()) {
                    return@flatMapMany Flux.empty()
                }
                var insert = this.dsl.insertInto(Tables.FLARE_REDACTION_RULE, Tables.FLARE_REDACTION_RULE.PATTERN)
                    .values(missing.first())
                for (pattern in missing.drop(1)) {
                    insert = insert.values(pattern)
                }
                Flux.from(insert.onConflictDoNothing().returning())
            }.map(FlareRedactionDetails.View::fromRecord)
            .collectList()
            .flatMapMany { added -> this.reload().thenMany(Flux.fromIterable(added)) }
    }

    private fun validated(raw: String): Mono<String> {
        val pattern = raw.trim()
        val error = RedactionScanner.validate(pattern)
            ?: return Mono.just(pattern)
        return Mono.error(ResponseStatusException(HttpStatus.BAD_REQUEST, error))
    }

    private fun ensureUnique(pattern: String, id: Long?): Mono<Void> {
        var condition = DSL.lower(Tables.FLARE_REDACTION_RULE.PATTERN).eq(pattern.lowercase())
        if (id != null) {
            condition = condition.and(Tables.FLARE_REDACTION_RULE.ID.ne(id))
        }
        return Mono.from(
            this.dsl.selectCount()
                .from(Tables.FLARE_REDACTION_RULE)
                .where(condition)
        ).flatMap { record ->
            if (record.value1() > 0) {
                Mono.error(this.conflict())
            } else {
                Mono.empty()
            }
        }
    }

    private fun isUniqueViolation(error: Throwable): Boolean {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is R2dbcException && cause.sqlState == UNIQUE_VIOLATION) {
                return true
            }
            cause = cause.cause
        }
        return false
    }

    private fun conflict(): ResponseStatusException {
        return ResponseStatusException(HttpStatus.CONFLICT, "A rule with this pattern already exists")
    }

}
