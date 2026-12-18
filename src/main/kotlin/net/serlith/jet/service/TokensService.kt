package net.serlith.jet.service

import net.serlith.jet.schema.Tables
import net.serlith.jet.types.user.FlareUserDetails
import net.serlith.jet.util.constantTimeEquals
import net.serlith.jet.util.generateRandomKey
import net.serlith.jet.util.generateToken
import net.serlith.jet.util.hashToken
import net.serlith.jet.util.parseToken
import org.jooq.DSLContext
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

@Service
class TokensService (
    private val dsl: DSLContext,
    private val sessions: WebSessionService,
    private val archiveService: ProfileArchiveService?,
) {

    fun fetchUser(token: String): Mono<FlareUserDetails.View> {
        return parseToken(token)
            .flatMap { tuple ->
                val id = tuple.t1
                return@flatMap Mono.from(
                    this.dsl.selectFrom(Tables.FLARE_USER)
                        .where(Tables.FLARE_USER.ID.eq(id))
                )
            }.filter { user ->
                return@filter constantTimeEquals(hashToken(token), user.tokenHash)
            }.map(FlareUserDetails.View::fromRecordTokenless)
    }

    fun fetchUsers(): Flux<FlareUserDetails.View> {
        return Flux.from(
            this.dsl.selectFrom(Tables.FLARE_USER)
        ).map(FlareUserDetails.View::fromRecordTokenless)
    }

    fun createUser(user: FlareUserDetails.Request): Mono<FlareUserDetails.View> {
        return Mono.from(
            this.dsl.transactionPublisher { trx ->
                val ctx = trx.dsl()
                Mono.from(
                    ctx.insertInto(Tables.FLARE_USER)
                        .set(Tables.FLARE_USER.NAME, user.name)
                        .set(Tables.FLARE_USER.TOKEN_HASH, hashToken(generateRandomKey(64)))
                        .set(Tables.FLARE_USER.CAN_MANAGE, user.canManage)
                        .returning()
                ).flatMap { inserted ->
                    val token = generateToken(inserted.id)
                    Mono.from(
                        ctx.update(Tables.FLARE_USER)
                            .set(Tables.FLARE_USER.TOKEN_HASH, hashToken(token))
                            .where(Tables.FLARE_USER.ID.eq(inserted.id))
                            .returning()
                    ).map { record -> FlareUserDetails.View.fromRecordAndToken(record, token) }
                }
            }
        )
    }

    fun updateUser(id: Long, user: FlareUserDetails.Update): Mono<FlareUserDetails.View> {
        return Mono.from(
            this.dsl.update(Tables.FLARE_USER)
                .set(Tables.FLARE_USER.NAME, user.name)
                .set(Tables.FLARE_USER.CAN_MANAGE, user.canManage)
                .where(Tables.FLARE_USER.ID.eq(id))
                .returning()
        ).flatMap { record ->
            val view = FlareUserDetails.View.fromRecordTokenless(record)
            if (record.canManage) {
                return@flatMap Mono.just(view)
            }
            return@flatMap this.sessions.revokeUser(record.id).thenReturn(view)
        }
    }

    fun resetUserToken(id: Long): Mono<FlareUserDetails.View> {
        val token = generateToken(id)
        return Mono.from(
            this.dsl.update(Tables.FLARE_USER)
                .set(Tables.FLARE_USER.TOKEN_HASH, hashToken(token))
                .where(Tables.FLARE_USER.ID.eq(id))
                .returning()
        ).flatMap { record ->
            this.sessions.revokeUser(record.id)
                .thenReturn(FlareUserDetails.View.fromRecordAndToken(record, token))
        }
    }

    fun deleteUser(id: Long): Mono<Int> {
        return Flux.from(
            this.dsl.select(Tables.FLARE_PROFILE.PROFILE_KEY)
                .from(Tables.FLARE_PROFILE)
                .where(Tables.FLARE_PROFILE.USER_ID.eq(id))
        ).map { record -> record.value1() }.collectList().flatMap { keys ->
            Mono.from(
                this.dsl.deleteFrom(Tables.FLARE_USER)
                    .where(Tables.FLARE_USER.ID.eq(id))
            ).flatMap { deleted ->
                if (deleted == 0 || keys.isEmpty() || this.archiveService == null) {
                    return@flatMap Mono.just(deleted)
                }
                return@flatMap this.archiveService.delete(keys).thenReturn(deleted)
            }
        }
    }

}
