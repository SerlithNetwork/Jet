package net.serlith.jet.database

import io.r2dbc.spi.ConnectionFactory
import net.serlith.jet.database.SchemaUpdater.Companion.CURRENT_SCHEMA_VERSION
import net.serlith.jet.database.SchemaUpdater.Companion.SCHEMA_VERSION_KEY
import net.serlith.jet.schema.Indexes
import net.serlith.jet.schema.Tables
import org.jooq.Constraint
import org.jooq.DSLContext
import org.jooq.Index
import org.jooq.RowCountQuery
import org.jooq.SQLDialect
import org.jooq.Table
import org.jooq.impl.DSL
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.InitializingBean
import org.springframework.stereotype.Component
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

@Component(SchemaInitializer.BEAN_NAME)
class SchemaInitializer(
    connectionFactory: ConnectionFactory,
) : InitializingBean {

    companion object {
        const val BEAN_NAME = "schemaInitializer"
    }

    private val logger = LoggerFactory.getLogger(this.javaClass)

    private val dsl: DSLContext = DSL.using(connectionFactory, SQLDialect.POSTGRES)

    override fun afterPropertiesSet() {
        Mono.from(this.createTable(this.dsl, Tables.FLARE_META)).block()
        Mono.from(this.createTable(this.dsl, Tables.FLARE_REDACTION_RULE)).block()

        val stored = this.readSchemaVersion()
        val updater = SchemaUpdater(this.dsl)

        if (stored != null) {
            this.logger.info("Database schema version: {}", stored)
            if (stored > CURRENT_SCHEMA_VERSION) {
                throw IllegalStateException(
                    "Database schema version ($stored) is newer than this build of Jet supports " +
                    "($CURRENT_SCHEMA_VERSION). Update Jet or restore a database backup."
                )
            }
            updater.update(stored)
            return
        }

        if (this.tableExists(Tables.FLARE_MANAGER)) {
            this.logger.info("Existing database without schema version found, recording baseline version 1")
            Mono.from(this.insertSchemaVersion(this.dsl, 1)).block()
            updater.update(1)
            return
        }

        this.logger.info("Empty database found, creating schema version {}...", CURRENT_SCHEMA_VERSION)
        this.createFreshSchema()
        this.logger.info("Database schema version {} created", CURRENT_SCHEMA_VERSION)
    }

    private fun readSchemaVersion(): Int? {
        val value = Mono.from(
            this.dsl.select(Tables.FLARE_META.V)
                .from(Tables.FLARE_META)
                .where(Tables.FLARE_META.K.eq(SCHEMA_VERSION_KEY))
        ).map { record -> record.value1() }.block() ?: return null

        return value.toIntOrNull()
            ?: throw IllegalStateException("Invalid database schema version '$value' in ${Tables.FLARE_META.name}")
    }

    private fun tableExists(table: Table<*>): Boolean {
        val tables = DSL.table(DSL.name("information_schema", "tables"))
        val schemaName = DSL.field(DSL.name("table_schema"), String::class.java)
        val tableName = DSL.field(DSL.name("table_name"), String::class.java)
        val count = Mono.from(
            this.dsl.selectCount()
                .from(tables)
                .where(schemaName.eq(DSL.currentSchema()))
                .and(tableName.eq(table.name))
        ).map { record -> record.value1() }.block() ?: 0
        return count > 0
    }

    private fun createFreshSchema() {
        Mono.from(
            this.dsl.transactionPublisher { trx ->
                val ctx = trx.dsl()
                val queries = listOf(
                    this.createTable(ctx, Tables.FLARE_MANAGER),
                    this.createTable(ctx, Tables.FLARE_USER),
                    this.createTable(ctx, Tables.FLARE_PROFILE),
                    this.createTable(ctx, Tables.FLARE_SAMPLE_DATA),
                    this.createIndex(ctx, Indexes.IDX_SAMPLE_DATA_PROFILE_KEY),
                    this.createTable(ctx, Tables.FLARE_SAMPLE_TIMELINE),
                    this.createIndex(ctx, Indexes.IDX_SAMPLE_TIMELINE_PROFILE_KEY),
                    this.createTable(ctx, Tables.FLARE_SESSION),
                    this.createIndex(ctx, Indexes.IDX_SESSION_MANAGER_ID),
                    this.createIndex(ctx, Indexes.IDX_SESSION_USER_ID),
                    this.createTable(ctx, Tables.FLARE_REDACTION_RULE),
                    this.insertSchemaVersion(ctx, CURRENT_SCHEMA_VERSION),
                )
                Flux.fromIterable(queries)
                    .concatMap { query -> Mono.from(query) }
                    .count()
            }
        ).block()
    }

    private fun createTable(ctx: DSLContext, table: Table<*>): RowCountQuery {
        return ctx.createTableIfNotExists(table)
            .columns(*table.fields())
            .constraints(this.constraintsOf(table))
    }

    private fun constraintsOf(table: Table<*>): List<Constraint> {
        val constraints = mutableListOf<Constraint>()
        table.primaryKey?.let { key ->
            constraints += DSL.constraint(key.unqualifiedName).primaryKey(*key.fieldsArray)
        }
        for (key in table.uniqueKeys) {
            constraints += DSL.constraint(key.unqualifiedName).unique(*key.fieldsArray)
        }
        for (fk in table.references) {
            constraints += DSL.constraint(fk.unqualifiedName)
                .foreignKey(*fk.fieldsArray)
                .references(fk.key.table, *fk.keyFieldsArray)
                .onDeleteCascade()
        }
        for (check in table.checks) {
            constraints += check.constraint()
        }
        return constraints
    }

    private fun createIndex(ctx: DSLContext, index: Index): RowCountQuery {
        val table = index.table ?: throw IllegalStateException("Index ${index.name} has no table")
        return ctx.createIndexIfNotExists(index).on(table, index.fields)
    }

    private fun insertSchemaVersion(ctx: DSLContext, version: Int): RowCountQuery {
        return ctx.insertInto(Tables.FLARE_META, Tables.FLARE_META.K, Tables.FLARE_META.V)
            .values(SCHEMA_VERSION_KEY, version.toString())
    }

}
