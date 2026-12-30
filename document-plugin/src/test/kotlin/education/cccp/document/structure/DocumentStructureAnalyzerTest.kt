// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.structure

import asciidoc.kernel.AsciiDocDiagnostic
import asciidoc.kernel.AsciiDocDiagnosticSeverity
import asciidoc.kernel.AsciiDocDocument
import asciidoc.kernel.AsciiDocEngineException
import asciidoc.kernel.AsciiDocImage
import asciidoc.kernel.AsciiDocListing
import asciidoc.kernel.AsciiDocParagraph
import asciidoc.kernel.AsciiDocReadOptions
import asciidoc.kernel.AsciiDocResult
import asciidoc.kernel.AsciiDocSection
import asciidoc.kernel.AsciiDocSource
import asciidoc.kernel.AsciiDocTable
import asciidoc.kernel.InlineText
import asciidoc.kernel.SourceLocation
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * GBL-016 US-6 — pure projection of the neutral AsciiDoc model to the
 * structure diagnostics report, plus explicit engine selection.
 */
class DocumentStructureAnalyzerTest {
    @Test
    fun `projects sections, block counts and diagnostics from the neutral model`() {
        val neutral =
            AsciiDocDocument(
                title = "Guide",
                authors = listOf("Author"),
                blocks =
                    listOf(
                        AsciiDocSection(
                            level = 1,
                            title = listOf(InlineText("Introduction")),
                            blocks =
                                listOf(
                                    AsciiDocParagraph(listOf(InlineText("Hello."))),
                                    AsciiDocListing("val x = 1", "kotlin"),
                                    AsciiDocTable(),
                                    AsciiDocImage("diagram.png"),
                                ),
                            location = SourceLocation("<memory>", 1),
                        ),
                    ),
            )
        val result =
            AsciiDocResult(
                document = neutral,
                diagnostics =
                    listOf(
                        AsciiDocDiagnostic(
                            severity = AsciiDocDiagnosticSeverity.WARNING,
                            location = SourceLocation("<memory>", 4),
                            message = "sample warning",
                        ),
                    ),
            )

        val report = DocumentStructureAnalyzer.analyze(result, "asciidoctorj")

        assertEquals("asciidoctorj", report.engine)
        assertEquals("Guide", report.title)
        assertEquals(listOf("Author"), report.authors)
        assertEquals(1, report.sections.size)
        assertEquals("Introduction", report.sections.single().title)
        assertEquals(1, report.sections.single().level)
        assertEquals(1, report.counts.sections)
        assertEquals(1, report.counts.paragraphs)
        assertEquals(1, report.counts.listings)
        assertEquals(1, report.counts.tables)
        assertEquals(1, report.counts.images)
        assertEquals(1, report.diagnostics.size)
        assertEquals("WARNING", report.diagnostics.single().severity)
        assertEquals(4, report.diagnostics.single().line)
        assertTrue(report.toJson().contains("\"engine\""))
        assertTrue(report.toJson().contains("Introduction"))
    }

    @Test
    fun `canonicalises engine aliases and exposes both available engines`() {
        assertEquals(setOf("asciidoctorj", "asciidoc-kmp"), DocumentAsciiDocReaders.availableEngineIds())
        assertEquals("asciidoc-kmp", DocumentAsciiDocReaders.canonical("kmp"))
        assertEquals("asciidoc-kmp", DocumentAsciiDocReaders.canonical("asciidoc-kmp"))
        assertEquals("asciidoc-kmp", DocumentAsciiDocReaders.canonical("asciidoc.kmp"))
        assertEquals("asciidoctorj", DocumentAsciiDocReaders.canonical("default"))
        assertEquals("asciidoctorj", DocumentAsciiDocReaders.canonical("asciidoctor-j"))
        assertEquals("asciidoctorj", DocumentAsciiDocReaders.canonical(null))
        assertEquals("asciidoctorj", DocumentAsciiDocReaders.canonical("  "))
    }

    @Test
    fun `an unknown engine id is refused explicitly`() {
        assertFailsWith<AsciiDocEngineException> {
            DocumentAsciiDocReaders.create("bogus-engine")
        }
    }

    @Test
    fun `reads an in-memory document through the kmp adapter and projects its structure`() {
        val reader = DocumentAsciiDocReaders.create("asciidoc-kmp")
        assertEquals("asciidoc-kmp", (reader as KernelDocumentAsciiDocReader).engineId)

        val result =
            reader.read(
                AsciiDocSource(text = "= Title\n\n== Introduction\n\nA paragraph.\n", path = "doc.adoc"),
                AsciiDocReadOptions(),
            )

        val report = DocumentStructureAnalyzer.analyze(result, "asciidoc-kmp")
        assertEquals("Title", report.title)
        assertEquals(listOf("Introduction"), report.sections.map { it.title })
        assertEquals(1, report.counts.sections)
        assertEquals(1, report.counts.paragraphs)
    }
}
