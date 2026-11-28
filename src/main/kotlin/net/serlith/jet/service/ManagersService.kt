package net.serlith.jet.service

import net.serlith.jet.schema.Tables
import net.serlith.jet.types.management.FlareManagerDetails
import org.jooq.DSLContext
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers

@Service
class ManagersService (
    private val dsl: DSLContext,
    private val encoder: PasswordEncoder,
    private val sessions: WebSessionService,
) {

    private val dummyHash: String by lazy {
        this.encoder.encode("jet-dummy-password")!!
    }

    fun authenticate(username: String, password: String): Mono<FlareManagerDetails.View> {
        return Mono.from(
            this.dsl.selectFrom(Tables.FLARE_MANAGER)
                .where(Tables.FLARE_MANAGER.USERNAME.eq(username))
        ).map { record -> java.util.Optional.of(record) }
            .defaultIfEmpty(java.util.Optional.empty())
            .publishOn(Schedulers.boundedElastic())
            .flatMap { optional ->
                val record = optional.orElse(null)
                val matches = this.encoder.matches(password, record?.password ?: this.dummyHash)
                if (record != null && matches) {
                    Mono.just(FlareManagerDetails.View.fromRecordPasswordless(record))
                } else {
                    Mono.empty()
                }
            }
    }

    fun fetchManagers(): Flux<FlareManagerDetails.View> {
        return Flux.from(
            this.dsl.selectFrom(Tables.FLARE_MANAGER)
        ).map(FlareManagerDetails.View::fromRecordPasswordless)
    }

    fun createManager(request: FlareManagerDetails.Request): Mono<FlareManagerDetails.View> {
        return Mono.fromCallable { this.encoder.encode(request.password)!! }
            .subscribeOn(Schedulers.boundedElastic())
            .flatMap { hash ->
                Mono.from(
                    this.dsl.insertInto(Tables.FLARE_MANAGER)
                        .set(Tables.FLARE_MANAGER.USERNAME, request.username)
                        .set(Tables.FLARE_MANAGER.PASSWORD, hash)
                        .returning()
                )
            }.map(FlareManagerDetails.View::fromRecordPasswordless)
    }

    fun updateManager(id: Long, request: FlareManagerDetails.Update): Mono<FlareManagerDetails.View> {
        return Mono.from(
            this.dsl.update(Tables.FLARE_MANAGER)
                .set(Tables.FLARE_MANAGER.USERNAME, request.username)
                .where(Tables.FLARE_MANAGER.ID.eq(id))
                .returning()
        ).map(FlareManagerDetails.View::fromRecordPasswordless)
    }

    fun resetManagerPassword(id: Long, request: FlareManagerDetails.Reset): Mono<FlareManagerDetails.View> {
        return Mono.fromCallable { this.encoder.encode(request.password)!! }
            .subscribeOn(Schedulers.boundedElastic())
            .flatMap { hash ->
                Mono.from(
                    this.dsl.update(Tables.FLARE_MANAGER)
                        .set(Tables.FLARE_MANAGER.PASSWORD, hash)
                        .where(Tables.FLARE_MANAGER.ID.eq(id))
                        .returning()
                )
            }.flatMap { record ->
                this.sessions.revokeManager(record.id)
                    .thenReturn(FlareManagerDetails.View.fromRecordPasswordless(record))
            }
    }

    fun deleteManager(id: Long): Mono<Int> {
        return Mono.from(
            this.dsl.deleteFrom(Tables.FLARE_MANAGER)
                .where(Tables.FLARE_MANAGER.ID.eq(id))
        )
    }

}
