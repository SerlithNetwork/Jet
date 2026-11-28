package net.serlith.jet.schema.tables

import net.serlith.jet.schema.Keys
import net.serlith.jet.schema.tables.records.FlareUserRecord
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

class FlareUser private constructor(
    alias: Name,
    aliased: Table<FlareUserRecord>?,
) : TableImpl<FlareUserRecord>(alias, null, aliased, null, DSL.comment(""), TableOptions.table()) {

    constructor() : this(DSL.name("flare_user"), null)

    @JvmField
    val ID: TableField<FlareUserRecord, Long> = createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).identity(true))

    @JvmField
    val NAME: TableField<FlareUserRecord, String> = createField(DSL.name("name"), SQLDataType.VARCHAR(64).nullable(false))

    @JvmField
    val TOKEN_HASH: TableField<FlareUserRecord, String> = createField(DSL.name("token_hash"), SQLDataType.VARCHAR(64).nullable(false))

    @JvmField
    val CAN_MANAGE: TableField<FlareUserRecord, Boolean> = createField(DSL.name("can_manage"), SQLDataType.BOOLEAN.nullable(false))

    @JvmField
    val CREATED_AT: TableField<FlareUserRecord, LocalDateTime> = createField(DSL.name("created_at"), SQLDataType.LOCALDATETIME.nullable(false).defaultValue(DSL.currentLocalDateTime()))

    override fun getRecordType(): Class<FlareUserRecord> = FlareUserRecord::class.java

    @Suppress("UNCHECKED_CAST")
    override fun getIdentity(): Identity<FlareUserRecord, Long> = super.getIdentity() as Identity<FlareUserRecord, Long>

    override fun getPrimaryKey(): UniqueKey<FlareUserRecord> = Keys.FLARE_USER_PKEY

    override fun getUniqueKeys(): List<UniqueKey<FlareUserRecord>> = listOf()

    override fun `as`(alias: String): FlareUser = FlareUser(DSL.name(alias), this)

    override fun `as`(alias: Name): FlareUser = FlareUser(alias, this)

}
