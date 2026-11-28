package net.serlith.jet.schema.tables.records

import net.serlith.jet.schema.Tables
import org.jooq.impl.UpdatableRecordImpl

class FlareMetaRecord : UpdatableRecordImpl<FlareMetaRecord>(Tables.FLARE_META) {

    var k: String
        get() = get(0) as String
        set(value) = set(0, value)

    var v: String
        get() = get(1) as String
        set(value) = set(1, value)

}
