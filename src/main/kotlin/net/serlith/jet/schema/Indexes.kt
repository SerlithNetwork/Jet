package net.serlith.jet.schema

import org.jooq.Index
import org.jooq.OrderField
import org.jooq.impl.DSL
import org.jooq.impl.Internal

object Indexes {

    @JvmField
    val IDX_SAMPLE_DATA_PROFILE_KEY: Index = Internal.createIndex(
        DSL.name("idx_sample_data_profile_key"),
        Tables.FLARE_SAMPLE_DATA,
        arrayOf<OrderField<*>>(Tables.FLARE_SAMPLE_DATA.PROFILE_KEY),
        false,
    )

    @JvmField
    val IDX_SAMPLE_TIMELINE_PROFILE_KEY: Index = Internal.createIndex(
        DSL.name("idx_sample_timeline_profile_key"),
        Tables.FLARE_SAMPLE_TIMELINE,
        arrayOf<OrderField<*>>(Tables.FLARE_SAMPLE_TIMELINE.PROFILE_KEY),
        false,
    )

    @JvmField
    val IDX_SESSION_MANAGER_ID: Index = Internal.createIndex(
        DSL.name("idx_session_manager_id"),
        Tables.FLARE_SESSION,
        arrayOf<OrderField<*>>(Tables.FLARE_SESSION.MANAGER_ID),
        false,
    )

    @JvmField
    val IDX_SESSION_USER_ID: Index = Internal.createIndex(
        DSL.name("idx_session_user_id"),
        Tables.FLARE_SESSION,
        arrayOf<OrderField<*>>(Tables.FLARE_SESSION.USER_ID),
        false,
    )

}
