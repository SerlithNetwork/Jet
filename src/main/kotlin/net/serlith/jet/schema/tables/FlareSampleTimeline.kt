package net.serlith.jet.schema.tables

import net.serlith.jet.schema.Indexes
import net.serlith.jet.schema.Keys
import net.serlith.jet.schema.tables.records.FlareSampleTimelineRecord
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

class FlareSampleTimeline private constructor(
    alias: Name,
    aliased: Table<FlareSampleTimelineRecord>?,
) : TableImpl<FlareSampleTimelineRecord>(alias, null, aliased, null, DSL.comment(""), TableOptions.table()) {

    constructor() : this(DSL.name("flare_sample_timeline"), null)

    @JvmField
    val ID: TableField<FlareSampleTimelineRecord, Long> = createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).identity(true))

    @JvmField
    val PROFILE_KEY: TableField<FlareSampleTimelineRecord, String> = createField(DSL.name("profile_key"), SQLDataType.VARCHAR(24).nullable(false))

    @JvmField
    val RAW: TableField<FlareSampleTimelineRecord, ByteArray> = createField(DSL.name("raw"), SQLDataType.BLOB.nullable(false))

    @JvmField
    val CREATED_AT: TableField<FlareSampleTimelineRecord, LocalDateTime> = createField(DSL.name("created_at"), SQLDataType.LOCALDATETIME.nullable(false).defaultValue(DSL.currentLocalDateTime()))

    override fun getRecordType(): Class<FlareSampleTimelineRecord> = FlareSampleTimelineRecord::class.java

    @Suppress("UNCHECKED_CAST")
    override fun getIdentity(): Identity<FlareSampleTimelineRecord, Long> = super.getIdentity() as Identity<FlareSampleTimelineRecord, Long>

    override fun getPrimaryKey(): UniqueKey<FlareSampleTimelineRecord> = Keys.FLARE_SAMPLE_TIMELINE_PKEY

    override fun getUniqueKeys(): List<UniqueKey<FlareSampleTimelineRecord>> = listOf()

    override fun getReferences(): List<ForeignKey<FlareSampleTimelineRecord, *>> = listOf(Keys.FX_SAMPLE_TIMELINE_PROFILE)

    override fun getIndexes(): List<Index> = listOf(Indexes.IDX_SAMPLE_TIMELINE_PROFILE_KEY)

    override fun `as`(alias: String): FlareSampleTimeline = FlareSampleTimeline(DSL.name(alias), this)

    override fun `as`(alias: Name): FlareSampleTimeline = FlareSampleTimeline(alias, this)

}
