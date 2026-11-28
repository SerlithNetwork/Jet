package net.serlith.jet.schema.tables

import net.serlith.jet.schema.Indexes
import net.serlith.jet.schema.Keys
import net.serlith.jet.schema.tables.records.FlareSampleDataRecord
import org.jooq.ForeignKey
import org.jooq.Identity
import org.jooq.Index
import org.jooq.Name
import org.jooq.Table
import org.jooq.TableField
import org.jooq.TableOptions
import org.jooq.UniqueKey
import org.jooq.impl.DSL
import org.jooq.impl.SQLDataType
import org.jooq.impl.TableImpl
import java.time.LocalDateTime

class FlareSampleData private constructor(
    alias: Name,
    aliased: Table<FlareSampleDataRecord>?,
) : TableImpl<FlareSampleDataRecord>(alias, null, aliased, null, DSL.comment(""), TableOptions.table()) {

    constructor() : this(DSL.name("flare_sample_data"), null)

    @JvmField
    val ID: TableField<FlareSampleDataRecord, Long> = createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).identity(true))

    @JvmField
    val PROFILE_KEY: TableField<FlareSampleDataRecord, String> = createField(DSL.name("profile_key"), SQLDataType.VARCHAR(24).nullable(false))

    @JvmField
    val RAW: TableField<FlareSampleDataRecord, ByteArray> = createField(DSL.name("raw"), SQLDataType.BLOB.nullable(false))

    @JvmField
    val CREATED_AT: TableField<FlareSampleDataRecord, LocalDateTime> = createField(DSL.name("created_at"), SQLDataType.LOCALDATETIME.nullable(false).defaultValue(DSL.currentLocalDateTime()))

    override fun getRecordType(): Class<FlareSampleDataRecord> = FlareSampleDataRecord::class.java

    @Suppress("UNCHECKED_CAST")
    override fun getIdentity(): Identity<FlareSampleDataRecord, Long> = super.getIdentity() as Identity<FlareSampleDataRecord, Long>

    override fun getPrimaryKey(): UniqueKey<FlareSampleDataRecord> = Keys.FLARE_SAMPLE_DATA_PKEY

    override fun getUniqueKeys(): List<UniqueKey<FlareSampleDataRecord>> = listOf()

    override fun getReferences(): List<ForeignKey<FlareSampleDataRecord, *>> = listOf(Keys.FK_SAMPLE_DATA_PROFILE)

    override fun getIndexes(): List<Index> = listOf(Indexes.IDX_SAMPLE_DATA_PROFILE_KEY)

    override fun `as`(alias: String): FlareSampleData = FlareSampleData(DSL.name(alias), this)

    override fun `as`(alias: Name): FlareSampleData = FlareSampleData(alias, this)

}
