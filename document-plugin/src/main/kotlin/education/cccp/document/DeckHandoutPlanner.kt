// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import java.io.File

public data class DeckHandoutTarget(
    val source: File,
    val format: DocumentFormat,
    val output: File,
)

/**
 * Pure planning contract for the `exportDeckHandout` task (GBL-035 /
 * `DOC-SLD-1`): a slide deck AsciiDoc source is converted to a trainer handout
 * in HTML or PDF. The planner is side-effect free and validates the request
 * before any AsciidoctorJ call.
 */
public object DeckHandoutPlanner {
    public val SUPPORTED_FORMATS: Set<DocumentFormat> = setOf(DocumentFormat.PDF, DocumentFormat.HTML)

    public fun parseFormat(raw: String?): DocumentFormat =
        when (raw?.trim()?.lowercase()) {
            null, "", "pdf" -> DocumentFormat.PDF
            "html", "html5" -> DocumentFormat.HTML
            else -> throw IllegalArgumentException("unsupported handout format '$raw' (expected pdf or html)")
        }

    public fun resolve(
        source: File,
        format: DocumentFormat,
        explicitOutput: File?,
        defaultOutputDir: File,
    ): DeckHandoutTarget {
        require(source.extension.equals("adoc", ignoreCase = true)) {
            "handout source must be an .adoc file, got: ${source.name}"
        }
        require(format in SUPPORTED_FORMATS) {
            "handout format ${format.name} is not supported (expected ${SUPPORTED_FORMATS.map { it.name }})"
        }
        val output = explicitOutput ?: File(defaultOutputDir, "${source.nameWithoutExtension}.${format.extension}")
        return DeckHandoutTarget(source, format, output)
    }
}
