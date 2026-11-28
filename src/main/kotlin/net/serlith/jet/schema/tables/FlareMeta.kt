package net.serlith.jet.schema.tables

import net.serlith.jet.schema.Keys
import net.serlith.jet.schema.tables.records.FlareMetaRecord
import org.jooq.Name
import org.jooq.Table
import org.jooq.TableField
import org.jooq.TableOptions
import org.jooq.UniqueKey
import org.jooq.impl.DSL
import org.jooq.impl.SQLDataType
import org.jooq.impl.TableImpl

class FlareMeta private constructor(
    alias: Name,
    aliased: Table<FlareMetaRecord>?,
) : TableImpl<FlareMetaRecord>(alias, null, aliased, null, DSL.comment(""), TableOptions.table()) {

    constructor() : this(DSL.name("flare_meta"), null)

    @JvmField
    val K: TableField<FlareMetaRecord, String> = createField(DSL.name("k"), SQLDataType.VARCHAR(32).nullable(false))

    @JvmField
    val V: TableField<FlareMetaRecord, String> = createField(DSL.name("v"), SQLDataType.VARCHAR(255).nullable(false))

    override fun getRecordType(): Class<FlareMetaRecord> = FlareMetaRecord::class.java

    override fun getPrimaryKey(): UniqueKey<FlareMetaRecord> = Keys.FLARE_META_PKEY

    override fun getUniqueKeys(): List<UniqueKey<FlareMetaRecord>> = listOf()

    override fun `as`(alias: String): FlareMeta = FlareMeta(DSL.name(alias), this)

    override fun `as`(alias: Name): FlareMeta = FlareMeta(alias, this)

}
