package net.serlith.jet.schema.tables.records

import net.serlith.jet.schema.Tables
import org.jooq.impl.UpdatableRecordImpl
import java.time.LocalDateTime

class FlareSessionRecord : UpdatableRecordImpl<FlareSessionRecord>(Tables.FLARE_SESSION) {

    var id: Long
        get() = get(0) as Long
        set(value) = set(0, value)

    var tokenHash: String
        get() = get(1) as String
        set(value) = set(1, value)

    var managerId: Long?
        get() = get(2) as Long?
        set(value) = set(2, value)

    var userId: Long?
        get() = get(3) as Long?
        set(value) = set(3, value)

    var createdAt: LocalDateTime
        get() = get(4) as LocalDateTime
        set(value) = set(4, value)

    var lastSeenAt: LocalDateTime
        get() = get(5) as LocalDateTime
        set(value) = set(5, value)

    var expiresAt: LocalDateTime
        get() = get(6) as LocalDateTime
        set(value) = set(6, value)

}
