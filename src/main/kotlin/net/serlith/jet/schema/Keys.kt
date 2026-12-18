package net.serlith.jet.schema

import net.serlith.jet.schema.tables.records.FlareManagerRecord
import net.serlith.jet.schema.tables.records.FlareMetaRecord
import net.serlith.jet.schema.tables.records.FlareProfileRecord
import net.serlith.jet.schema.tables.records.FlareRedactionRuleRecord
import net.serlith.jet.schema.tables.records.FlareSampleDataRecord
import net.serlith.jet.schema.tables.records.FlareSampleTimelineRecord
import net.serlith.jet.schema.tables.records.FlareSessionRecord
import net.serlith.jet.schema.tables.records.FlareUserRecord
import org.jooq.ForeignKey
import org.jooq.TableField
import org.jooq.UniqueKey
import org.jooq.impl.DSL
import org.jooq.impl.Internal

object Keys {

    @JvmField
    val FLARE_META_PKEY: UniqueKey<FlareMetaRecord> = Internal.createUniqueKey(
        Tables.FLARE_META, DSL.name("flare_meta_pkey"),
        arrayOf<TableField<FlareMetaRecord, *>>(Tables.FLARE_META.K), true,
    )

    @JvmField
    val FLARE_MANAGER_PKEY: UniqueKey<FlareManagerRecord> = Internal.createUniqueKey(
        Tables.FLARE_MANAGER, DSL.name("flare_manager_pkey"),
        arrayOf<TableField<FlareManagerRecord, *>>(Tables.FLARE_MANAGER.ID), true,
    )

    @JvmField
    val FLARE_USER_PKEY: UniqueKey<FlareUserRecord> = Internal.createUniqueKey(
        Tables.FLARE_USER, DSL.name("flare_user_pkey"),
        arrayOf<TableField<FlareUserRecord, *>>(Tables.FLARE_USER.ID), true,
    )

    @JvmField
    val FLARE_PROFILE_PKEY: UniqueKey<FlareProfileRecord> = Internal.createUniqueKey(
        Tables.FLARE_PROFILE, DSL.name("flare_profile_pkey"),
        arrayOf<TableField<FlareProfileRecord, *>>(Tables.FLARE_PROFILE.ID), true,
    )

    @JvmField
    val FLARE_SAMPLE_DATA_PKEY: UniqueKey<FlareSampleDataRecord> = Internal.createUniqueKey(
        Tables.FLARE_SAMPLE_DATA, DSL.name("flare_sample_data_pkey"),
        arrayOf<TableField<FlareSampleDataRecord, *>>(Tables.FLARE_SAMPLE_DATA.ID), true,
    )

    @JvmField
    val FLARE_SAMPLE_TIMELINE_PKEY: UniqueKey<FlareSampleTimelineRecord> = Internal.createUniqueKey(
        Tables.FLARE_SAMPLE_TIMELINE, DSL.name("flare_sample_timeline_pkey"),
        arrayOf<TableField<FlareSampleTimelineRecord, *>>(Tables.FLARE_SAMPLE_TIMELINE.ID), true,
    )

    @JvmField
    val FLARE_PROFILE_PROFILE_KEY_KEY: UniqueKey<FlareProfileRecord> = Internal.createUniqueKey(
        Tables.FLARE_PROFILE, DSL.name("flare_profile_profile_key_key"),
        arrayOf<TableField<FlareProfileRecord, *>>(Tables.FLARE_PROFILE.PROFILE_KEY), true,
    )

    @JvmField
    val FK_FLARE_USER: ForeignKey<FlareProfileRecord, FlareUserRecord> = Internal.createForeignKey(
        Tables.FLARE_PROFILE, DSL.name("fk_flare_user"),
        arrayOf<TableField<FlareProfileRecord, *>>(Tables.FLARE_PROFILE.USER_ID),
        FLARE_USER_PKEY,
        arrayOf<TableField<FlareUserRecord, *>>(Tables.FLARE_USER.ID),
        true,
    )

    @JvmField
    val FK_SAMPLE_DATA_PROFILE: ForeignKey<FlareSampleDataRecord, FlareProfileRecord> = Internal.createForeignKey(
        Tables.FLARE_SAMPLE_DATA, DSL.name("fk_sample_data_profile"),
        arrayOf<TableField<FlareSampleDataRecord, *>>(Tables.FLARE_SAMPLE_DATA.PROFILE_KEY),
        FLARE_PROFILE_PROFILE_KEY_KEY,
        arrayOf<TableField<FlareProfileRecord, *>>(Tables.FLARE_PROFILE.PROFILE_KEY),
        true,
    )

    @JvmField
    val FX_SAMPLE_TIMELINE_PROFILE: ForeignKey<FlareSampleTimelineRecord, FlareProfileRecord> = Internal.createForeignKey(
        Tables.FLARE_SAMPLE_TIMELINE, DSL.name("fk_sample_timeline_profile"),
        arrayOf<TableField<FlareSampleTimelineRecord, *>>(Tables.FLARE_SAMPLE_TIMELINE.PROFILE_KEY),
        FLARE_PROFILE_PROFILE_KEY_KEY,
        arrayOf<TableField<FlareProfileRecord, *>>(Tables.FLARE_PROFILE.PROFILE_KEY),
        true,
    )

    @JvmField
    val FLARE_SESSION_PKEY: UniqueKey<FlareSessionRecord> = Internal.createUniqueKey(
        Tables.FLARE_SESSION, DSL.name("flare_session_pkey"),
        arrayOf<TableField<FlareSessionRecord, *>>(Tables.FLARE_SESSION.ID), true,
    )

    @JvmField
    val FLARE_SESSION_TOKEN_HASH_KEY: UniqueKey<FlareSessionRecord> = Internal.createUniqueKey(
        Tables.FLARE_SESSION, DSL.name("flare_session_token_hash_key"),
        arrayOf<TableField<FlareSessionRecord, *>>(Tables.FLARE_SESSION.TOKEN_HASH), true,
    )

    @JvmField
    val FK_SESSION_MANAGER: ForeignKey<FlareSessionRecord, FlareManagerRecord> = Internal.createForeignKey(
        Tables.FLARE_SESSION, DSL.name("fk_session_manager"),
        arrayOf<TableField<FlareSessionRecord, *>>(Tables.FLARE_SESSION.MANAGER_ID),
        FLARE_MANAGER_PKEY,
        arrayOf<TableField<FlareManagerRecord, *>>(Tables.FLARE_MANAGER.ID),
        true,
    )

    @JvmField
    val FK_SESSION_USER: ForeignKey<FlareSessionRecord, FlareUserRecord> = Internal.createForeignKey(
        Tables.FLARE_SESSION, DSL.name("fk_session_user"),
        arrayOf<TableField<FlareSessionRecord, *>>(Tables.FLARE_SESSION.USER_ID),
        FLARE_USER_PKEY,
        arrayOf<TableField<FlareUserRecord, *>>(Tables.FLARE_USER.ID),
        true,
    )

    @JvmField
    val FLARE_REDACTION_RULE_PKEY: UniqueKey<FlareRedactionRuleRecord> = Internal.createUniqueKey(
        Tables.FLARE_REDACTION_RULE, DSL.name("flare_redaction_rule_pkey"),
        arrayOf<TableField<FlareRedactionRuleRecord, *>>(Tables.FLARE_REDACTION_RULE.ID), true,
    )

    @JvmField
    val FLARE_REDACTION_RULE_PATTERN_KEY: UniqueKey<FlareRedactionRuleRecord> = Internal.createUniqueKey(
        Tables.FLARE_REDACTION_RULE, DSL.name("flare_redaction_rule_pattern_key"),
        arrayOf<TableField<FlareRedactionRuleRecord, *>>(Tables.FLARE_REDACTION_RULE.PATTERN), true,
    )

}
