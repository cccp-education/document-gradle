// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DOC-TOC-MACRO (S-107) — `toc::[]` must survive the parse/render round trip.
 *
 * Measured on cheroliv.com: re-rendering an article (a delta translation)
 * turned the macro into a paragraph and emitted `toc:: []` (with a space), so the
 * published table of contents disappeared (`toc-macro-lost`, 10 articles on the
 * `zh` re-run).
 */
class TocMacroRoundTripTest {
    private val parser = AsciiDocParser()

    @Test
    fun `toc macro survives a parse render round trip`() {
        val body =
            """
            Intro.

            toc::[]

            == Section

            Body.
            """.trimIndent()

        val blocks = parser.parseBody(body)
        val rendered = AsciiDocRenderer().renderBlocks(blocks)

        assertTrue(blocks.any { it is PivotBlock.BlockMacro && it.name == "toc" })
        assertTrue(rendered.contains("toc::[]"), "rendered: $rendered")
        assertFalse(rendered.contains("toc:: []"), "the macro must not gain a space: $rendered")
        assertEquals(
            DocumentTranslator.structureSignature(blocks),
            DocumentTranslator.structureSignature(parser.parseBody(rendered)),
        )
    }

    @Test
    fun `toc macro keeps its attributes`() {
        val blocks = parser.parseBody("toc::[title=\"Table\"]\n")
        val rendered = AsciiDocRenderer().renderBlocks(blocks)

        assertTrue(rendered.contains("toc::[title=\"Table\"]"), rendered)
    }
}
