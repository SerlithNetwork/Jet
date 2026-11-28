package net.serlith.jet.schema.tables.records

import net.serlith.jet.schema.Tables
import org.jooq.impl.UpdatableRecordImpl
import java.time.LocalDateTime

class FlareManagerRecord : UpdatableRecordImpl<FlareManagerRecord>(Tables.FLARE_MANAGER) {

    var id: Long
        get() = get(0) as Long
        set(value) = set(0, value)

    var username: String
        get() = get(1) as String
        set(value) = set(1, value)

    var password: String
        get() = get(2) as String
        set(value) = set(2, value)

    var createdAt: LocalDateTime
        get() = get(3) as LocalDateTime
        set(value) = set(3, value)

}
