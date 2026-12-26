// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.validation

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature

@JsonInclude(JsonInclude.Include.NON_NULL)
public data class TableValidationReportEntry(
    val article: String,
    val tableIndex: Int,
    val status: String,
    val reason: String? = null,
)

public data class TableValidationReport(
    val entries: List<TableValidationReportEntry>,
) {
    public fun toJson(): String {
        val mapper = ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT)
        return mapper.writeValueAsString(this)
    }

    public companion object {
        public fun fromResults(results: List<TableValidationResult.Invalid>): TableValidationReport {
            val entries =
                results.map { r ->
                    TableValidationReportEntry(
                        article = r.articleTitle,
                        tableIndex = r.tableIndex,
                        status = "INVALID",
                        reason = r.reason,
                    )
                }
            return TableValidationReport(entries)
        }

        public fun empty(): TableValidationReport = TableValidationReport(emptyList())
    }
}
