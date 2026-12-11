package document.translation

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ParagraphListMarkerRepairTest {
    private fun text(value: String): List<PivotInline> = listOf(PivotInline.Text(value, true))

    @Test
    fun `strips unordered markers introduced at the start of every line`() {
        val source = text("Le fichier définit la stratégie.\nIl est complet.")
        val translated = text("* Le fichier définit la stratégie.\n* Il est complet.")

        val repaired = ParagraphListMarkerRepair.repair(source, translated)

        assertEquals("Le fichier définit la stratégie.", (repaired[0] as PivotInline.Text).text.lines()[0])
        assertEquals("Il est complet.", (repaired[0] as PivotInline.Text).text.lines()[1])
    }

    @Test
    fun `strips ordered and dot markers`() {
        val source = text("Un.\nDeux.")
        val translated =
            listOf(
                PivotInline.Text("1. Un.", true),
                PivotInline.LineBreak,
                PivotInline.Text(". Deux.", true),
            )

        val repaired = ParagraphListMarkerRepair.repair(source, translated)

        assertEquals("Un.", (repaired[0] as PivotInline.Text).text)
        assertEquals("Deux.", (repaired[2] as PivotInline.Text).text)
    }

    @Test
    fun `keeps the translated inlines untouched when no marker was introduced`() {
        val source = text("Bonjour.")
        val translated = listOf(PivotInline.Text("Bonjour traduit.", true))

        assertSame(translated[0], ParagraphListMarkerRepair.repair(source, translated)[0])
    }

    @Test
    fun `never rewrites a source that already carries a marker`() {
        val source = text("* Légitime.")
        val translated = text("* Légitime traduit.")

        assertEquals(translated, ParagraphListMarkerRepair.repair(source, translated))
    }

    @Test
    fun `preserves non-text inlines and is idempotent`() {
        val source =
            listOf(
                PivotInline.Text("Le ", true),
                PivotInline.Code("code"),
                PivotInline.Text(" est utile.", true),
            )
        val translated =
            listOf(
                PivotInline.Text("* Le ", true),
                PivotInline.Code("code"),
                PivotInline.Text(" est utile.", true),
            )

        val once = ParagraphListMarkerRepair.repair(source, translated)
        val twice = ParagraphListMarkerRepair.repair(source, once)

        assertEquals("Le ", (once[0] as PivotInline.Text).text)
        assertEquals(translated[1], once[1])
        assertEquals(once, twice)
    }
}
