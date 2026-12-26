// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ParagraphListMarkerRepairTest {
    private fun text(value: String): List<PivotInline> = listOf(PivotInline.Text(value, true))

    @Test
    fun `strips unordered markers introduced at the start of every line`() {
        val translated = text("* Le fichier définit la stratégie.\n* Il est complet.")

        val repaired = ParagraphListMarkerRepair.repair(translated)

        assertEquals("Le fichier définit la stratégie.", (repaired[0] as PivotInline.Text).text.lines()[0])
        assertEquals("Il est complet.", (repaired[0] as PivotInline.Text).text.lines()[1])
    }

    @Test
    fun `strips ordered and dot markers`() {
        val translated =
            listOf(
                PivotInline.Text("1. Un.", true),
                PivotInline.LineBreak,
                PivotInline.Text(". Deux.", true),
            )

        val repaired = ParagraphListMarkerRepair.repair(translated)

        assertEquals("Un.", (repaired[0] as PivotInline.Text).text)
        assertEquals("Deux.", (repaired[2] as PivotInline.Text).text)
    }

    @Test
    fun `keeps the translated inlines untouched when no marker was introduced`() {
        val translated = listOf(PivotInline.Text("Bonjour traduit.", true))

        assertSame(translated[0], ParagraphListMarkerRepair.repair(translated)[0])
    }

    @Test
    fun `strips a marker even when the parsed block is a paragraph (indented list continuation)`() {
        // AsciiDocParser treats an indented bullet (`   * item`) as a paragraph;
        // stripping the marker keeps the block kind stable on re-render.
        val translated = text("* Légitime traduit.")

        assertEquals(
            "Légitime traduit.",
            (ParagraphListMarkerRepair.repair(translated)[0] as PivotInline.Text).text,
        )
    }

    @Test
    fun `preserves non-text inlines and is idempotent`() {
        val translated =
            listOf(
                PivotInline.Text("* Le ", true),
                PivotInline.Code("code"),
                PivotInline.Text(" est utile.", true),
            )

        val once = ParagraphListMarkerRepair.repair(translated)
        val twice = ParagraphListMarkerRepair.repair(once)

        assertEquals("Le ", (once[0] as PivotInline.Text).text)
        assertEquals(translated[1], once[1])
        assertEquals(once, twice)
    }
}
