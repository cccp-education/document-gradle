// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.zip.ZipFile
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * DOC-A11Y / GBL-011-3 — the converter injects the accessible rendering
 * contract: `:lang:` (HTML/EPUB language) and the EPUB post-processing
 * (image `alt`, OPF accessibility metadata).
 */
class DocumentConverterA11yTest {
    @TempDir
    lateinit var dir: File

    private fun source(content: String = "= Accessible\n\n== Section\n\nParagraphe."): DocumentSource =
        DocumentSource(File(dir, "doc.adoc").apply { writeText(content) })

    @Test
    fun `conversionRequest injects the document language`() {
        val request =
            DocumentConverter.conversionRequest(
                backend = "html5",
                theme = DocumentTheme(),
                format = DocumentFormat.HTML,
                outputFile = null,
                language = "en",
            )

        assertEquals("en", request.attributes["lang"])
    }

    @Test
    fun `convertToHtml emits the language on the html element`() {
        val html = DocumentConverter.convertToHtml(source(), language = "de")

        assertTrue(html.contains("<html lang=\"de\""), "the html element must carry the document language")
    }

    @Test
    fun `convertToEpub post-processes language and accessibility metadata`() {
        val output = File(dir, "book.epub")

        DocumentConverter.convertToEpub(source(), output, language = "de")

        ZipFile(output).use { zip ->
            val xhtml =
                zip
                    .entries()
                    .asSequence()
                    .filter { it.name.endsWith(".xhtml") }
                    .joinToString("\n") { zip.getInputStream(it).bufferedReader().readText() }
            val opf =
                zip
                    .entries()
                    .asSequence()
                    .first { it.name.endsWith(".opf") }
                    .let { zip.getInputStream(it).bufferedReader().readText() }
            assertTrue(xhtml.contains("lang=\"de\""), "the EPUB XHTML must carry the document language")
            assertTrue(opf.contains("schema:accessMode"), "the OPF must declare the EPUB 3 accessibility metadata")
        }
    }
}
