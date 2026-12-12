package net.serlith.jet.database

import net.serlith.jet.schema.Tables
import org.jooq.DSLContext
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.InitializingBean
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import reactor.core.publisher.Mono


@Component
class DatabaseInitializer (
    private val dsl: DSLContext,
    private val encoder: PasswordEncoder,
) : InitializingBean {

    private final val logger = LoggerFactory.getLogger(this.javaClass)

    @Value($$"${jet.manager.username}")
    private lateinit var username: String

    @Value($$"${jet.manager.password}")
    private lateinit var password: String

    override fun afterPropertiesSet() {
        val managers = Mono.from(
            this.dsl.selectCount().from(Tables.FLARE_MANAGER)
        ).map { record -> record.value1() }.block() ?: 0
        if (managers > 0) {
            return
        }

        if (this.password.isBlank()) {
            throw IllegalStateException(
                "No manager exists yet and no password has been provided to initialize one. Set JET_MANAGER_PASSWORD and restart."
            )
        }

        if (this.password.length !in 8..64) {
            throw IllegalStateException(
                "The manager password must be between 8 and 64 characters long. Fix JET_MANAGER_PASSWORD and restart."
            )
        }

        this.logger.info("Initializing default manager user...")
        val user = Mono.from(
            this.dsl.insertInto(Tables.FLARE_MANAGER)
                .set(Tables.FLARE_MANAGER.USERNAME, this.username)
                .set(Tables.FLARE_MANAGER.PASSWORD, this.encoder.encode(this.password))
                .returning()
        ).block() ?: throw IllegalStateException("Failed to create manager user.")
        this.logger.info("Successfully initialized [{}] as manager.", user.username)
    }

}
