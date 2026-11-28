package net.serlith.jet.service

import net.serlith.jet.schema.Tables
import net.serlith.jet.types.management.FlareManagerDetails
import net.serlith.jet.types.user.FlareUserDetails
import net.serlith.jet.util.sha256Hex
import org.jooq.DSLContext
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.security.SecureRandom
import java.time.Duration
import java.time.LocalDateTime
import java.util.Base64
import java.util.concurrent.TimeUnit

@Service
class WebSessionService(
    private val dsl: DSLContext,

    @Value($$"${jet.session.idle-hours}")
    idleHours: Long,

    @Value($$"${jet.session.absolute-days}")
    absoluteDays: Long,
) {

    enum class Kind(val cookieName: String) {
        MANAGER("jet_manager_session"),
        USER("jet_user_session"),
    }

    sealed interface Principal {
        data class Manager(val manager: FlareManagerDetails.View) : Principal
        data class User(val user: FlareUserDetails.View) : Principal
    }

    private val logger = LoggerFactory.getLogger(this.javaClass)
    private val random = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()

    val idleTimeout: Duration = Duration.ofHours(idleHours)
    val absoluteLifetime: Duration = Duration.ofDays(absoluteDays)
    private val slideInterval: Duration = Duration.ofMinutes(1)

    init {
        require(!this.idleTimeout.isNegative && !this.idleTimeout.isZero) { "jet.session.idle-hours must be positive" }
        require(!this.absoluteLifetime.isNegative && !this.absoluteLifetime.isZero) { "jet.session.absolute-days must be positive" }
    }

    fun create(kind: Kind, principalId: Long): Mono<String> {
        val bytes = ByteArray(32).also(this.random::nextBytes)
        val value = this.encoder.encodeToString(bytes)
        val now = LocalDateTime.now()
        val session = Tables.FLARE_SESSION
        return Mono.from(
            this.dsl.insertInto(session)
                .set(session.TOKEN_HASH, sha256Hex(value))
                .set(session.MANAGER_ID, if (kind == Kind.MANAGER) principalId else null)
                .set(session.USER_ID, if (kind == Kind.USER) principalId else null)
                .set(session.CREATED_AT, now)
                .set(session.LAST_SEEN_AT, now)
                .set(session.EXPIRES_AT, now.plus(this.absoluteLifetime))
        ).thenReturn(value)
    }

    fun resolve(kind: Kind, value: String?): Mono<Principal> {
        if (value.isNullOrBlank() || value.length > 128) {
            return Mono.empty()
        }
        val session = Tables.FLARE_SESSION
        val now = LocalDateTime.now()
        val valid = session.TOKEN_HASH.eq(sha256Hex(value))
            .and(session.EXPIRES_AT.gt(now))
            .and(session.LAST_SEEN_AT.gt(now.minus(this.idleTimeout)))

        return when (kind) {
            // The inner join on the matching foreign key guarantees the row is of the requested kind
            Kind.MANAGER -> Mono.from(
                this.dsl.select(session.ID, session.LAST_SEEN_AT, *Tables.FLARE_MANAGER.fields())
                    .from(session)
                    .join(Tables.FLARE_MANAGER).on(Tables.FLARE_MANAGER.ID.eq(session.MANAGER_ID))
                    .where(valid)
            ).flatMap { record ->
                this.slide(record.get(session.ID), record.get(session.LAST_SEEN_AT), now)
                    .thenReturn<Principal>(Principal.Manager(
                        FlareManagerDetails.View.fromRecordPasswordless(record.into(Tables.FLARE_MANAGER))
                    ))
            }
            Kind.USER -> Mono.from(
                this.dsl.select(session.ID, session.LAST_SEEN_AT, *Tables.FLARE_USER.fields())
                    .from(session)
                    .join(Tables.FLARE_USER).on(Tables.FLARE_USER.ID.eq(session.USER_ID))
                    .where(valid)
            ).flatMap { record ->
                this.slide(record.get(session.ID), record.get(session.LAST_SEEN_AT), now)
                    .thenReturn<Principal>(Principal.User(
                        FlareUserDetails.View.fromRecordTokenless(record.into(Tables.FLARE_USER))
                    ))
            }
        }
    }

    private fun slide(id: Long, lastSeenAt: LocalDateTime, now: LocalDateTime): Mono<Int> {
        if (Duration.between(lastSeenAt, now) < this.slideInterval) {
            return Mono.just(0)
        }
        val session = Tables.FLARE_SESSION
        return Mono.from(
            this.dsl.update(session)
                .set(session.LAST_SEEN_AT, now)
                .where(session.ID.eq(id))
                .and(session.LAST_SEEN_AT.lt(now.minus(this.slideInterval)))
        ).onErrorResume { e ->
            this.logger.warn("Failed to refresh session {}: {}", id, e.message)
            Mono.just(0)
        }
    }

    fun revoke(kind: Kind, value: String?): Mono<Int> {
        if (value.isNullOrBlank() || value.length > 128) {
            return Mono.just(0)
        }
        val session = Tables.FLARE_SESSION
        val ofKind = when (kind) {
            Kind.MANAGER -> session.MANAGER_ID.isNotNull
            Kind.USER -> session.USER_ID.isNotNull
        }
        return Mono.from(
            this.dsl.deleteFrom(session)
                .where(session.TOKEN_HASH.eq(sha256Hex(value)))
                .and(ofKind)
        )
    }

    fun revokeManager(managerId: Long): Mono<Int> {
        return Mono.from(
            this.dsl.deleteFrom(Tables.FLARE_SESSION)
                .where(Tables.FLARE_SESSION.MANAGER_ID.eq(managerId))
        )
    }

    fun revokeUser(userId: Long): Mono<Int> {
        return Mono.from(
            this.dsl.deleteFrom(Tables.FLARE_SESSION)
                .where(Tables.FLARE_SESSION.USER_ID.eq(userId))
        )
    }

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.HOURS)
    fun purgeExpiredSessions(): Mono<Void> {
        val now = LocalDateTime.now()
        val session = Tables.FLARE_SESSION
        return Mono.from(
            this.dsl.deleteFrom(session)
                .where(session.EXPIRES_AT.le(now))
                .or(session.LAST_SEEN_AT.le(now.minus(this.idleTimeout)))
        ).doOnNext { count ->
            if (count > 0) {
                this.logger.info("Purged {} expired sessions", count)
            }
        }.then()
    }

}
