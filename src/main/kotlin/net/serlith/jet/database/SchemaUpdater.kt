package net.serlith.jet.database

import net.serlith.jet.schema.Tables
import org.jooq.DSLContext
import org.jooq.RowCountQuery
import org.slf4j.LoggerFactory
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

class SchemaUpdater(
    private val dsl: DSLContext,
) {

    companion object {
        const val CURRENT_SCHEMA_VERSION: Int = 1

        const val SCHEMA_VERSION_KEY: String = "schema_ver"
    }

    private val logger = LoggerFactory.getLogger(this.javaClass)

    fun update(from: Int): Int {
        var version = from

        // if (version == 1) {
        //     update1To2()
        //     version = 2
        // }

        if (version != CURRENT_SCHEMA_VERSION) {
            throw IllegalStateException(
                "No upgrade path from database schema version $from to $CURRENT_SCHEMA_VERSION"
            )
        }
        return version
    }

    // private fun update1To2() = this.runStep(1, 2) { ctx ->
    //     listOf(
    //         ctx.alterTable(Tables.FLARE_PROFILE).add(...),
    //     )
    // }

    internal fun runStep(from: Int, to: Int, step: (DSLContext) -> List<RowCountQuery>) {
        this.logger.info("Updating database schema from version {} to {}...", from, to)
        Mono.from(
            this.dsl.transactionPublisher { trx ->
                val ctx = trx.dsl()
                Flux.fromIterable(step(ctx) + setSchemaVersion(ctx, to))
                    .concatMap { query -> Mono.from(query) }
                    .count()
            }
        ).block()
        this.logger.info("Database schema updated to version {}", to)
    }

    private fun setSchemaVersion(ctx: DSLContext, version: Int): RowCountQuery {
        return ctx.update(Tables.FLARE_META)
            .set(Tables.FLARE_META.V, version.toString())
            .where(Tables.FLARE_META.K.eq(SCHEMA_VERSION_KEY))
    }

}
