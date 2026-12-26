// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.a11y.DocumentA11yAttributes
import org.asciidoctor.SafeMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

/**
 * DOC-PRO-QUALITY (P1-5) — the [ConversionOptions] value object groups the
 * conversion parameters and drives the options overloads of [DocumentConverter].
 */
class ConversionOptionsTest {
    private fun source(): DocumentSource {
        val dir = Files.createTempDirectory("conversion-options").toFile()
        val file = File(dir, "doc.adoc").apply { writeText("= Title\n\nText.") }
        return DocumentSource(file)
    }

    @Test
    fun `defaults reflect the secure conversion defaults`() {
        val options = ConversionOptions()

        assertEquals(DocumentTheme(), options.theme)
        assertEquals(SafeMode.SAFE, options.safeMode)
        assertEquals(DocumentA11yAttributes.DEFAULT_LANGUAGE, options.language)
    }

    @Test
    fun `options overload drives the html conversion attributes`() {
        val html =
            DocumentConverter.convertToHtml(
                source(),
                ConversionOptions(language = "de", safeMode = SafeMode.SERVER),
            )

        assertTrue(html.contains("lang=\"de\""), "the options language must be injected as :lang:")
    }

    @Test
    fun `options overload drives the file conversion path`() {
        val source = source()
        val output = File(source.file.parentFile, "doc.html")

        DocumentConverter.convertToFile(source, "html5", output, ConversionOptions(language = "es"))

        assertTrue(output.readText().contains("lang=\"es\""), "the options language must reach the file conversion")
    }
}
