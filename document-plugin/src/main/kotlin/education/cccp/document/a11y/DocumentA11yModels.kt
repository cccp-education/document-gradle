// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.a11y

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.KotlinModule

/** DOC-A11Y — stable rule identifiers. */
public object DocumentA11yRules {
    public const val HTML_LANG_MISSING: String = "html-lang-missing"
    public const val HTML_IMAGE_ALT_MISSING: String = "html-image-alt-missing"
    public const val HTML_TABLE_HEADER_MISSING: String = "html-table-header-missing"
    public const val HTML_H1_MISSING: String = "html-h1-missing"
    public const val EPUB_LANG_MISSING: String = "epub-lang-missing"
    public const val EPUB_IMAGE_ALT_MISSING: String = "epub-image-alt-missing"
    public const val EPUB_TABLE_HEADER_MISSING: String = "epub-table-header-missing"
    public const val EPUB_ACCESSIBILITY_METADATA_MISSING: String = "epub-accessibility-metadata-missing"
    public const val EPUB_UNREADABLE: String = "epub-unreadable"
    public const val PDF_NOT_TAGGED: String = "pdf-not-tagged"
}

/** DOC-A11Y — finding severities, aligned with the academy consumer. */
public object DocumentA11ySeverity {
    public const val ERROR: String = "ERROR"
    public const val WARNING: String = "WARNING"
    public const val INFO: String = "INFO"
}

/**
 * DOC-A11Y — one finding of the producer report.
 *
 * The field names are the **consumer contract**: academy's
 * `ProducerReportInspector` reads `rule`, `severity`, `location`, `message`.
 */
public data class DocumentA11yFinding(
    val rule: String,
    val severity: String,
    val location: String,
    val message: String,
)

/** DOC-A11Y — small factory shared by the inspectors. */
internal fun a11yFinding(
    rule: String,
    severity: String,
    location: String,
    message: String,
): DocumentA11yFinding = DocumentA11yFinding(rule = rule, severity = severity, location = location, message = message)

/** DOC-A11Y — the findings and declared limits of one deliverable kind. */
public data class DeliverableA11yReport(
    val kind: String,
    val findings: List<DocumentA11yFinding> = emptyList(),
    val limits: List<String> = emptyList(),
)

/**
 * DOC-A11Y — the accessibility report written next to the generated artifacts.
 *
 * Contract: `a11y-report.json`, `deliverables[].kind` (HTML/EPUB/PDF),
 * `findings[]` and `limits[]`. It is consumed by academy's
 * `ProducerReportInspector` (`GBL-011-3`), so the JSON shape is a public
 * interface, not an internal detail.
 */
public data class DocumentA11yReport(
    val version: Int = 1,
    val deliverables: List<DeliverableA11yReport> = emptyList(),
) {
    public fun toJson(): String = mapper().writerWithDefaultPrettyPrinter().writeValueAsString(this)

    public companion object {
        private fun mapper(): ObjectMapper = ObjectMapper().registerModule(KotlinModule.Builder().build())

        public fun fromJson(text: String): DocumentA11yReport = mapper().readValue(text, DocumentA11yReport::class.java)
    }
}
