package net.serlith.jet.schema.tables.records

import net.serlith.jet.schema.Tables
import org.jooq.impl.UpdatableRecordImpl
import java.time.LocalDateTime

class FlareProfileRecord : UpdatableRecordImpl<FlareProfileRecord>(Tables.FLARE_PROFILE) {

    var id: Long
        get() = get(0) as Long
        set(value) = set(0, value)

    var userId: Long
        get() = get(1) as Long
        set(value) = set(1, value)

    var profileKey: String?
        get() = get(2) as String?
        set(value) = set(2, value)

    var serverBrand: String
        get() = get(3) as String
        set(value) = set(3, value)

    var serverVersion: String
        get() = get(4) as String
        set(value) = set(4, value)

    var osFamily: String
        get() = get(5) as String
        set(value) = set(5, value)

    var osVersion: String
        get() = get(6) as String
        set(value) = set(6, value)

    var jvmVendor: String
        get() = get(7) as String
        set(value) = set(7, value)

    var jvmVersion: String
        get() = get(8) as String
        set(value) = set(8, value)

    var storage: String
        get() = get(9) as String
        set(value) = set(9, value)

    var dataSamples: Int
        get() = get(10) as Int
        set(value) = set(10, value)

    var timelineSamples: Int
        get() = get(11) as Int
        set(value) = set(11, value)

    var raw: ByteArray
        get() = get(12) as ByteArray
        set(value) = set(12, value)

    var refreshedAt: LocalDateTime
        get() = get(13) as LocalDateTime
        set(value) = set(13, value)

    var createdAt: LocalDateTime
        get() = get(14) as LocalDateTime
        set(value) = set(14, value)

}
