package net.serlith.jet.schema

import net.serlith.jet.schema.tables.FlareManager
import net.serlith.jet.schema.tables.FlareMeta
import net.serlith.jet.schema.tables.FlareProfile
import net.serlith.jet.schema.tables.FlareRedactionRule
import net.serlith.jet.schema.tables.FlareSampleData
import net.serlith.jet.schema.tables.FlareSampleTimeline
import net.serlith.jet.schema.tables.FlareSession
import net.serlith.jet.schema.tables.FlareUser

object Tables {

    @JvmField
    val FLARE_META = FlareMeta()

    @JvmField
    val FLARE_MANAGER = FlareManager()

    @JvmField
    val FLARE_USER = FlareUser()

    @JvmField
    val FLARE_PROFILE = FlareProfile()

    @JvmField
    val FLARE_SAMPLE_DATA = FlareSampleData()

    @JvmField
    val FLARE_SAMPLE_TIMELINE = FlareSampleTimeline()

    @JvmField
    val FLARE_SESSION = FlareSession()

    @JvmField
    val FLARE_REDACTION_RULE = FlareRedactionRule()

}
