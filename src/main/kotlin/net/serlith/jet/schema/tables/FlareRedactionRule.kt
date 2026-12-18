package net.serlith.jet.schema.tables

import net.serlith.jet.schema.Keys
import net.serlith.jet.schema.tables.records.FlareRedactionRuleRecord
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

class FlareRedactionRule private constructor(
    alias: Name,
    aliased: Table<FlareRedactionRuleRecord>?,
) : TableImpl<FlareRedactionRuleRecord>(alias, null, aliased, null, DSL.comment(""), TableOptions.table()) {

    constructor() : this(DSL.name("flare_redaction_rule"), null)

    @JvmField
    val ID: TableField<FlareRedactionRuleRecord, Long> = createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).identity(true))

    @JvmField
    val PATTERN: TableField<FlareRedactionRuleRecord, String> = createField(DSL.name("pattern"), SQLDataType.VARCHAR(128).nullable(false))

    @JvmField
    val CREATED_AT: TableField<FlareRedactionRuleRecord, LocalDateTime> = createField(DSL.name("created_at"), SQLDataType.LOCALDATETIME.nullable(false).defaultValue(DSL.currentLocalDateTime()))

    override fun getRecordType(): Class<FlareRedactionRuleRecord> = FlareRedactionRuleRecord::class.java

    @Suppress("UNCHECKED_CAST")
    override fun getIdentity(): Identity<FlareRedactionRuleRecord, Long> = super.getIdentity() as Identity<FlareRedactionRuleRecord, Long>

    override fun getPrimaryKey(): UniqueKey<FlareRedactionRuleRecord> = Keys.FLARE_REDACTION_RULE_PKEY

    override fun getUniqueKeys(): List<UniqueKey<FlareRedactionRuleRecord>> = listOf(Keys.FLARE_REDACTION_RULE_PATTERN_KEY)

    override fun `as`(alias: String): FlareRedactionRule = FlareRedactionRule(DSL.name(alias), this)

    override fun `as`(alias: Name): FlareRedactionRule = FlareRedactionRule(alias, this)

}
