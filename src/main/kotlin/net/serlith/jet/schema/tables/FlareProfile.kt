package net.serlith.jet.schema.tables

import net.serlith.jet.schema.Keys
import net.serlith.jet.schema.tables.records.FlareProfileRecord
import org.jooq.ForeignKey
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

class FlareProfile private constructor(
    alias: Name,
    aliased: Table<FlareProfileRecord>?,
) : TableImpl<FlareProfileRecord>(alias, null, aliased, null, DSL.comment(""), TableOptions.table()) {

    constructor() : this(DSL.name("flare_profile"), null)

    @JvmField
    val ID: TableField<FlareProfileRecord, Long> = createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).identity(true))

    @JvmField
    val USER_ID: TableField<FlareProfileRecord, Long> = createField(DSL.name("user_id"), SQLDataType.BIGINT.nullable(false))

    @JvmField
    val PROFILE_KEY: TableField<FlareProfileRecord, String> = createField(DSL.name("profile_key"), SQLDataType.VARCHAR(24).nullable(true))

    @JvmField
    val SERVER_BRAND: TableField<FlareProfileRecord, String> = createField(DSL.name("server_brand"), SQLDataType.VARCHAR(255).nullable(false))

    @JvmField
    val SERVER_VERSION: TableField<FlareProfileRecord, String> = createField(DSL.name("server_version"), SQLDataType.VARCHAR(255).nullable(false))

    @JvmField
    val OS_FAMILY: TableField<FlareProfileRecord, String> = createField(DSL.name("os_family"), SQLDataType.VARCHAR(255).nullable(false))

    @JvmField
    val OS_VERSION: TableField<FlareProfileRecord, String> = createField(DSL.name("os_version"), SQLDataType.VARCHAR(255).nullable(false))

    @JvmField
    val JVM_VENDOR: TableField<FlareProfileRecord, String> = createField(DSL.name("jvm_vendor"), SQLDataType.VARCHAR(255).nullable(false))

    @JvmField
    val JVM_VERSION: TableField<FlareProfileRecord, String> = createField(DSL.name("jvm_version"), SQLDataType.VARCHAR(255).nullable(false))

    @JvmField
    val STORAGE: TableField<FlareProfileRecord, String> = createField(DSL.name("storage"), SQLDataType.VARCHAR(24).nullable(false))

    @JvmField
    val DATA_SAMPLES: TableField<FlareProfileRecord, Int> = createField(DSL.name("data_samples"), SQLDataType.INTEGER.nullable(false).defaultValue(DSL.inline(0)))

    @JvmField
    val TIMELINE_SAMPLES: TableField<FlareProfileRecord, Int> = createField(DSL.name("timeline_samples"), SQLDataType.INTEGER.nullable(false).defaultValue(DSL.inline(0)))

    @JvmField
    val RAW: TableField<FlareProfileRecord, ByteArray> = createField(DSL.name("raw"), SQLDataType.BLOB.nullable(true))

    @JvmField
    val REFRESHED_AT: TableField<FlareProfileRecord, LocalDateTime> = createField(DSL.name("refreshed_at"), SQLDataType.LOCALDATETIME.nullable(false).defaultValue(DSL.currentLocalDateTime()))

    @JvmField
    val CREATED_AT: TableField<FlareProfileRecord, LocalDateTime> = createField(DSL.name("created_at"), SQLDataType.LOCALDATETIME.nullable(false).defaultValue(DSL.currentLocalDateTime()))

    override fun getRecordType(): Class<FlareProfileRecord> = FlareProfileRecord::class.java

    @Suppress("UNCHECKED_CAST")
    override fun getIdentity(): Identity<FlareProfileRecord, Long> = super.getIdentity() as Identity<FlareProfileRecord, Long>

    override fun getPrimaryKey(): UniqueKey<FlareProfileRecord> = Keys.FLARE_PROFILE_PKEY

    override fun getUniqueKeys(): List<UniqueKey<FlareProfileRecord>> = listOf(Keys.FLARE_PROFILE_PROFILE_KEY_KEY)

    override fun getReferences(): List<ForeignKey<FlareProfileRecord, *>> = listOf(Keys.FK_FLARE_USER)

    override fun `as`(alias: String): FlareProfile = FlareProfile(DSL.name(alias), this)

    override fun `as`(alias: Name): FlareProfile = FlareProfile(alias, this)

}
