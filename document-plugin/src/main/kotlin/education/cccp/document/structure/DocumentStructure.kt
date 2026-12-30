// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.structure

import asciidoc.kernel.AsciiDocAdmonition
import asciidoc.kernel.AsciiDocBlock
import asciidoc.kernel.AsciiDocBreak
import asciidoc.kernel.AsciiDocComment
import asciidoc.kernel.AsciiDocContainer
import asciidoc.kernel.AsciiDocDescriptionList
import asciidoc.kernel.AsciiDocImage
import asciidoc.kernel.AsciiDocList
import asciidoc.kernel.AsciiDocListing
import asciidoc.kernel.AsciiDocLiteral
import asciidoc.kernel.AsciiDocParagraph
import asciidoc.kernel.AsciiDocResult
import asciidoc.kernel.AsciiDocSection
import asciidoc.kernel.AsciiDocTable
import asciidoc.kernel.AsciiDocUnknownBlock
import asciidoc.kernel.plainText
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature

/** One section outline entry of the neutral AsciiDoc structure. */
@JsonInclude(JsonInclude.Include.NON_NULL)
internal data class DocumentStructureSection(
    val level: Int,
    val title: String,
    val line: Int?,
)

/** Deterministic block counts of a neutral AsciiDoc document. */
@JsonInclude(JsonInclude.Include.NON_NULL)
internal data class DocumentStructureCounts(
    val sections: Int,
    val paragraphs: Int,
    val listings: Int,
    val literals: Int,
    val lists: Int,
    val descriptionLists: Int,
    val tables: Int,
    val admonitions: Int,
    val containers: Int,
    val images: Int,
    val breaks: Int,
    val comments: Int,
    val unknown: Int,
)

/** One neutral-reader diagnostic, projected to the report shape. */
@JsonInclude(JsonInclude.Include.NON_NULL)
internal data class DocumentStructureDiagnostic(
    val severity: String,
    val line: Int?,
    val path: String?,
    val message: String,
)

/**
 * JSON report of the neutral AsciiDoc structure diagnostics
 * (`structure-diagnostics.json`, GBL-016 US-6).
 *
 * The renderer is not involved: the report is a pure projection of the
 * engine-neutral model and its diagnostics.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
internal data class DocumentStructureReport(
    val engine: String,
    val title: String?,
    val authors: List<String>,
    val sections: List<DocumentStructureSection>,
    val counts: DocumentStructureCounts,
    val diagnostics: List<DocumentStructureDiagnostic>,
) {
    fun toJson(): String {
        val mapper = ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT)
        return mapper.writeValueAsString(this)
    }
}

/** Pure projection of an [AsciiDocResult] to the deterministic structure report. */
internal object DocumentStructureAnalyzer {
    fun analyze(
        result: AsciiDocResult,
        engineId: String,
    ): DocumentStructureReport {
        val sections = mutableListOf<DocumentStructureSection>()
        val counts = MutableCounts()
        result.document.blocks.forEach { visit(it, sections, counts) }
        val diagnostics =
            result.diagnostics.map { diagnostic ->
                DocumentStructureDiagnostic(
                    severity = diagnostic.severity.name,
                    line = diagnostic.location?.line,
                    path = diagnostic.location?.path,
                    message = diagnostic.message,
                )
            }
        return DocumentStructureReport(
            engine = engineId,
            title = result.document.title,
            authors = result.document.authors,
            sections = sections,
            counts = counts.toImmutable(),
            diagnostics = diagnostics,
        )
    }

    private fun visit(
        block: AsciiDocBlock,
        sections: MutableList<DocumentStructureSection>,
        counts: MutableCounts,
    ) {
        when (block) {
            is AsciiDocSection -> {
                sections +=
                    DocumentStructureSection(
                        level = block.level,
                        title = block.title.plainText(),
                        line = block.location?.line,
                    )
                counts.sections++
                block.blocks.forEach { visit(it, sections, counts) }
            }
            is AsciiDocParagraph -> counts.paragraphs++
            is AsciiDocListing -> counts.listings++
            is AsciiDocLiteral -> counts.literals++
            is AsciiDocList -> counts.lists++
            is AsciiDocDescriptionList -> {
                counts.descriptionLists++
                block.items.forEach { item -> item.blocks.forEach { visit(it, sections, counts) } }
            }
            is AsciiDocTable -> counts.tables++
            is AsciiDocAdmonition -> {
                counts.admonitions++
                block.blocks.forEach { visit(it, sections, counts) }
            }
            is AsciiDocContainer -> {
                counts.containers++
                block.blocks.forEach { visit(it, sections, counts) }
            }
            is AsciiDocImage -> counts.images++
            is AsciiDocBreak -> counts.breaks++
            is AsciiDocComment -> counts.comments++
            is AsciiDocUnknownBlock -> counts.unknown++
        }
    }

    private class MutableCounts {
        var sections: Int = 0
        var paragraphs: Int = 0
        var listings: Int = 0
        var literals: Int = 0
        var lists: Int = 0
        var descriptionLists: Int = 0
        var tables: Int = 0
        var admonitions: Int = 0
        var containers: Int = 0
        var images: Int = 0
        var breaks: Int = 0
        var comments: Int = 0
        var unknown: Int = 0

        fun toImmutable(): DocumentStructureCounts =
            DocumentStructureCounts(
                sections = sections,
                paragraphs = paragraphs,
                listings = listings,
                literals = literals,
                lists = lists,
                descriptionLists = descriptionLists,
                tables = tables,
                admonitions = admonitions,
                containers = containers,
                images = images,
                breaks = breaks,
                comments = comments,
                unknown = unknown,
            )
    }
}
