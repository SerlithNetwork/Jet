package net.serlith.jet.schema.tables.records

import net.serlith.jet.schema.Tables
import org.jooq.impl.UpdatableRecordImpl
import java.time.LocalDateTime

class FlareUserRecord : UpdatableRecordImpl<FlareUserRecord>(Tables.FLARE_USER) {

    var id: Long
        get() = get(0) as Long
        set(value) = set(0, value)

    var name: String
        get() = get(1) as String
        set(value) = set(1, value)

    var tokenHash: String
        get() = get(2) as String
        set(value) = set(2, value)

    var canManage: Boolean
        get() = get(3) as Boolean
        set(value) = set(3, value)

    var createdAt: LocalDateTime
        get() = get(4) as LocalDateTime
        set(value) = set(4, value)

}
