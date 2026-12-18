package net.serlith.jet.types.management

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank
import net.serlith.jet.schema.tables.records.FlareRedactionRuleRecord
import net.serlith.jet.types.IAudited
import java.time.LocalDateTime

abstract class FlareRedactionDetails {

    abstract val pattern: String

    data class Request(
        @field:NotBlank(message = "Pattern must not be blank")
        override val pattern: String,
    ): FlareRedactionDetails()

    data class View(
        override val id: Long,
        override val pattern: String,

        @field:JsonProperty("created_at")
        override val createdAt: LocalDateTime,
    ): FlareRedactionDetails(), IAudited {

        companion object {
            fun fromRecord(record: FlareRedactionRuleRecord): View {
                return View(
                    id = record.id,
                    pattern = record.pattern,
                    createdAt = record.createdAt,
                )
            }
        }

    }

    data class Test(
        val content: String,
    )

}
