package document.smoke

import document.BookImageRewriter
import document.DocumentConverter
import document.DocumentSource
import document.DocumentTheme
import document.epub.EpubValidationResult
import document.epub.LibEpubCheckAdapter
import document.pdf.PdfBoxValidatorAdapter
import document.pdf.PdfValidationResult
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * GBL-019 US-2 — deliverable smoke of the document pipeline (pilot).
 *
 * The smoke does not re-test a task: it converts a *reduced, versioned fixture*
 * through the production converter ([DocumentConverter]) and asserts *usage*
 * properties of the resulting artefacts with the real validators (PDFBox,
 * epubcheck). The fixture carries a **domain defect**: `ghost-diagram.png` is a
 * ghost image (caption recognised by OCR, file never materialised — the real
 * corpus defect). The production image rewriter repairs it, so a deliverable
 * that silently ships a dangling figure fails here.
 *
 * The verdict is recorded as TSV in the file named by the `smoke.checksFile`
 * system property: the `writeSmokeReport` task parses it, derives the verdict
 * and writes `build/smoke/report.json` (GBL-019 US-1 mechanics). No build-plugin
 * class is on this test classpath by design — the checks file is the only
 * contract.
 */
@Tag("smoke")
class DocumentSmokeTest {
    @TempDir
    lateinit var workDir: File

    @Test
    fun `repaired book converts to a usable PDF and a valid EPUB`() {
        val started = System.currentTimeMillis()
        val checks = mutableListOf<Check>()

        val raw = fixture("smoke/smoke-book.adoc").readText()
        assertTrue(raw.contains("image::ghost-diagram.png"), "the fixture must carry the ghost image defect")

        // Production ghost repair (DOC-BOOK-IMAGES): the page has no scan, so the
        // dangling directive is dropped. The source itself is never mutated.
        val repaired = BookImageRewriter.repair(raw, workDir, pageScan = null)
        checks +=
            Check(
                id = "image-ghost-repaired",
                passed = !repaired.contains("ghost-diagram.png"),
                detail = "ghost directives repaired=${if (repaired.contains("ghost-diagram.png")) 0 else 1}",
            )

        val source = workDir.resolve("smoke-book.adoc").apply { writeText(repaired) }
        val pdf = workDir.resolve("smoke-book.pdf")
        val epub = workDir.resolve("smoke-book.epub")
        DocumentConverter.convertToPdf(DocumentSource(source), pdf, DocumentTheme())
        DocumentConverter.convertToEpub(DocumentSource(source), epub, DocumentTheme())

        val pdfText = Loader.loadPDF(pdf).use { document -> PDFTextStripper().getText(document) }
        val pages = Loader.loadPDF(pdf).use { document -> document.numberOfPages }
        checks += Check(id = "pdf-pages", passed = pages >= 2, detail = "pages=$pages (expected >= 2)")
        checks +=
            Check(
                id = "pdf-toc-title",
                passed = pdfText.contains("First Section"),
                detail = "toc title 'First Section' ${if (pdfText.contains("First Section")) "present" else "missing"}",
            )

        val pdfValidation = PdfBoxValidatorAdapter().validate(pdf)
        checks +=
            Check(
                id = "pdf-structure",
                passed = pdfValidation is PdfValidationResult.Valid,
                detail =
                    when (pdfValidation) {
                        is PdfValidationResult.Valid -> "VALID"
                        is PdfValidationResult.Invalid -> pdfValidation.issues.joinToString("; ")
                    },
            )

        val epubValidation = LibEpubCheckAdapter().validate(epub)
        checks +=
            Check(
                id = "epub-valid",
                passed = epubValidation is EpubValidationResult.Valid,
                detail =
                    when (epubValidation) {
                        is EpubValidationResult.Valid -> "VALID"
                        is EpubValidationResult.Invalid -> epubValidation.issues.joinToString("; ")
                    },
            )

        writeChecks(checks, System.currentTimeMillis() - started)

        // Usage property — the reader can actually read the book: the title is in
        // the PDF, the section is named, and every check passed.
        assertTrue(pdfText.contains("Deliverable Smoke Book"), "the PDF must carry the book title")
        assertEquals(emptyList(), checks.filterNot { it.passed }, "every smoke check must pass")
    }

    private fun fixture(path: String): File {
        val resource = javaClass.classLoader.getResource(path) ?: fail("fixture not found on the classpath: $path")
        return File(resource.toURI())
    }

    private fun writeChecks(
        checks: List<Check>,
        durationMs: Long,
    ) {
        val target = System.getProperty("smoke.checksFile") ?: return
        val file = File(target)
        file.parentFile?.mkdirs()
        file.writeText(
            buildString {
                appendLine("artifact=pdf")
                appendLine("durationMs=$durationMs")
                checks.forEach { check ->
                    appendLine("${if (check.passed) "PASS" else "FAIL"}\t${check.id}\t${check.detail}")
                }
            },
        )
    }

    private data class Check(
        val id: String,
        val passed: Boolean,
        val detail: String,
    )
}
