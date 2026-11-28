package net.serlith.jet.schema.tables

import net.serlith.jet.schema.Keys
import net.serlith.jet.schema.tables.records.FlareManagerRecord
import org.jooq.Identity
import org.jooq.Name
import org.jooq.Table
import org.jooq.TableField
import org.jooq.TableOptions
import org.jooq.UniqueKey
import org.jooq.impl.DSL
import org.jooq.impl.SQLDataType
import org.jooq.impl.TableImpl
import java.time.LocalDateTime

class FlareManager private constructor(
    alias: Name,
    aliased: Table<FlareManagerRecord>?,
) : TableImpl<FlareManagerRecord>(alias, null, aliased, null, DSL.comment(""), TableOptions.table()) {

    constructor() : this(DSL.name("flare_manager"), null)

    @JvmField
    val ID: TableField<FlareManagerRecord, Long> = createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).identity(true))

    @JvmField
    val USERNAME: TableField<FlareManagerRecord, String> = createField(DSL.name("username"), SQLDataType.VARCHAR(64).nullable(false))

    @JvmField
    val PASSWORD: TableField<FlareManagerRecord, String> = createField(DSL.name("password"), SQLDataType.VARCHAR(128).nullable(false))

    @JvmField
    val CREATED_AT: TableField<FlareManagerRecord, LocalDateTime> = createField(DSL.name("created_at"), SQLDataType.LOCALDATETIME.nullable(false).defaultValue(DSL.currentLocalDateTime()))

    override fun getRecordType(): Class<FlareManagerRecord> = FlareManagerRecord::class.java

    @Suppress("UNCHECKED_CAST")
    override fun getIdentity(): Identity<FlareManagerRecord, Long> = super.getIdentity() as Identity<FlareManagerRecord, Long>

    override fun getPrimaryKey(): UniqueKey<FlareManagerRecord> = Keys.FLARE_MANAGER_PKEY

    override fun getUniqueKeys(): List<UniqueKey<FlareManagerRecord>> = listOf()

    override fun `as`(alias: String): FlareManager = FlareManager(DSL.name(alias), this)

    override fun `as`(alias: Name): FlareManager = FlareManager(alias, this)

}
