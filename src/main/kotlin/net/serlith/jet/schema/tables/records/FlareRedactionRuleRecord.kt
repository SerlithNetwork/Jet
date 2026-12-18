package net.serlith.jet.schema.tables.records

import net.serlith.jet.schema.Tables
import org.jooq.impl.UpdatableRecordImpl
import java.time.LocalDateTime

class FlareRedactionRuleRecord : UpdatableRecordImpl<FlareRedactionRuleRecord>(Tables.FLARE_REDACTION_RULE) {

    var id: Long
        get() = get(0) as Long
        set(value) = set(0, value)

    var pattern: String
        get() = get(1) as String
        set(value) = set(1, value)

    var createdAt: LocalDateTime
        get() = get(2) as LocalDateTime
        set(value) = set(2, value)

}
