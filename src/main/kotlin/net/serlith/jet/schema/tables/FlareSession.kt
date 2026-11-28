package net.serlith.jet.schema.tables

import net.serlith.jet.schema.Indexes
import net.serlith.jet.schema.Keys
import net.serlith.jet.schema.tables.records.FlareSessionRecord
import org.jooq.Check
import org.jooq.ForeignKey
import org.jooq.Identity
import org.jooq.Index
import org.jooq.Name
import org.jooq.Table
import org.jooq.TableField
import org.jooq.TableOptions
import org.jooq.UniqueKey
import org.jooq.impl.DSL
import org.jooq.impl.Internal
import org.jooq.impl.SQLDataType
import org.jooq.impl.TableImpl
import java.time.LocalDateTime

class FlareSession private constructor(
    alias: Name,
    aliased: Table<FlareSessionRecord>?,
) : TableImpl<FlareSessionRecord>(alias, null, aliased, null, DSL.comment(""), TableOptions.table()) {

    constructor() : this(DSL.name("flare_session"), null)

    @JvmField
    val ID: TableField<FlareSessionRecord, Long> = createField(DSL.name("id"), SQLDataType.BIGINT.nullable(false).identity(true))

    @JvmField
    val TOKEN_HASH: TableField<FlareSessionRecord, String> = createField(DSL.name("token_hash"), SQLDataType.VARCHAR(64).nullable(false))

    @JvmField
    val MANAGER_ID: TableField<FlareSessionRecord, Long> = createField(DSL.name("manager_id"), SQLDataType.BIGINT.nullable(true))

    @JvmField
    val USER_ID: TableField<FlareSessionRecord, Long> = createField(DSL.name("user_id"), SQLDataType.BIGINT.nullable(true))

    @JvmField
    val CREATED_AT: TableField<FlareSessionRecord, LocalDateTime> = createField(DSL.name("created_at"), SQLDataType.LOCALDATETIME.nullable(false))

    @JvmField
    val LAST_SEEN_AT: TableField<FlareSessionRecord, LocalDateTime> = createField(DSL.name("last_seen_at"), SQLDataType.LOCALDATETIME.nullable(false))

    @JvmField
    val EXPIRES_AT: TableField<FlareSessionRecord, LocalDateTime> = createField(DSL.name("expires_at"), SQLDataType.LOCALDATETIME.nullable(false))

    override fun getRecordType(): Class<FlareSessionRecord> = FlareSessionRecord::class.java

    @Suppress("UNCHECKED_CAST")
    override fun getIdentity(): Identity<FlareSessionRecord, Long> = super.getIdentity() as Identity<FlareSessionRecord, Long>

    override fun getPrimaryKey(): UniqueKey<FlareSessionRecord> = Keys.FLARE_SESSION_PKEY

    override fun getUniqueKeys(): List<UniqueKey<FlareSessionRecord>> = listOf(Keys.FLARE_SESSION_TOKEN_HASH_KEY)

    override fun getReferences(): List<ForeignKey<FlareSessionRecord, *>> = listOf(Keys.FK_SESSION_MANAGER, Keys.FK_SESSION_USER)

    override fun getIndexes(): List<Index> = listOf(Indexes.IDX_SESSION_MANAGER_ID, Indexes.IDX_SESSION_USER_ID)

    override fun getChecks(): List<Check<FlareSessionRecord>> = listOf(
        Internal.createCheck(
            this, DSL.name("ck_session_principal"),
            "(manager_id IS NOT NULL AND user_id IS NULL) OR (manager_id IS NULL AND user_id IS NOT NULL)",
            true,
        )
    )

    override fun `as`(alias: String): FlareSession = FlareSession(DSL.name(alias), this)

    override fun `as`(alias: Name): FlareSession = FlareSession(alias, this)

}
