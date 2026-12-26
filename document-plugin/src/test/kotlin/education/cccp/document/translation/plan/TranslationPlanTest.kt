// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.plan

import education.cccp.document.translation.DescriptionItem
import education.cccp.document.translation.PivotArticle
import education.cccp.document.translation.PivotBlock
import education.cccp.document.translation.PivotFrontmatter
import education.cccp.document.translation.PivotInline
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * US-3 DOC-TRANSLATION-PIPELINE — deterministic leaf selection. No LLM.
 */
class TranslationPlanTest {
    private fun frontmatter() =
        PivotFrontmatter(
            title = "T",
            date = "2026-01-01",
            type = "post",
            status = "published",
        )

    private fun article(vararg blocks: PivotBlock) = PivotArticle(frontmatter(), blocks.toList())

    private fun text(value: String) = PivotInline.Text(value, true)

    @Test
    fun `heading and paragraph become prose leaves`() {
        val plan =
            TranslationPlanner.plan(
                article(
                    PivotBlock.Heading(1, "Titre", true),
                    PivotBlock.Paragraph(listOf(text("Bonjour le monde"))),
                ),
                "doc",
            )

        assertEquals(2, plan.proseCount)
        assertEquals(LeafKind.HEADING, plan.proseLeaves[0].kind)
        assertEquals(LeafKind.PARAGRAPH, plan.proseLeaves[1].kind)
        assertTrue(plan.codeComments.isEmpty())
    }

    @Test
    fun `bold and link label carry their kind`() {
        val plan =
            TranslationPlanner.plan(
                article(
                    PivotBlock.Paragraph(
                        listOf(
                            PivotInline.Bold("gras ici", true),
                            PivotInline.Link("https://x", "libellé lien", true),
                        ),
                    ),
                ),
                "doc",
            )

        assertEquals(listOf(LeafKind.BOLD, LeafKind.LINK_LABEL), plan.proseLeaves.map { it.kind })
        assertEquals(listOf("gras ici", "libellé lien"), plan.proseLeaves.map { it.text })
    }

    @Test
    fun `inline code is never prose`() {
        val plan =
            TranslationPlanner.plan(
                article(PivotBlock.Paragraph(listOf(PivotInline.Code("List<String>"), text("du texte")))),
                "doc",
            )

        assertEquals(1, plan.proseCount)
        assertEquals("du texte", plan.proseLeaves.single().text)
    }

    @Test
    fun `list items are distinct leaves`() {
        val plan =
            TranslationPlanner.plan(
                article(
                    PivotBlock.ListBlock(
                        ordered = false,
                        items =
                            listOf(
                                listOf(text("premier point")),
                                listOf(text("second point")),
                            ),
                    ),
                ),
                "doc",
            )

        assertEquals(2, plan.proseCount)
        assertEquals(listOf(LeafKind.LIST_ITEM, LeafKind.LIST_ITEM), plan.proseLeaves.map { it.kind })
    }

    @Test
    fun `table header and cells are distinct leaves`() {
        val table =
            PivotBlock.Table(
                cols = "2",
                header = listOf(listOf(text("Colonne"))),
                rows = listOf(listOf(listOf(text("valeur")))),
            )

        val plan = TranslationPlanner.plan(article(table), "doc")

        assertEquals(listOf(LeafKind.TABLE_HEADER, LeafKind.TABLE_CELL), plan.proseLeaves.map { it.kind })
    }

    @Test
    fun `description list term and definition`() {
        val list =
            PivotBlock.DescriptionList(
                listOf(DescriptionItem(listOf(text("Terme")), listOf(text("Définition ici")))),
            )

        val plan = TranslationPlanner.plan(article(list), "doc")

        assertEquals(
            listOf(LeafKind.DESCRIPTION_TERM, LeafKind.DESCRIPTION_DEFINITION),
            plan.proseLeaves.map { it.kind },
        )
    }

    @Test
    fun `admonition content is traversed`() {
        val admonition =
            PivotBlock.Admonition("NOTE", listOf(PivotBlock.Paragraph(listOf(text("contenu note")))))

        val plan = TranslationPlanner.plan(article(admonition), "doc")

        assertEquals(1, plan.proseCount)
    }

    @Test
    fun `source comments never mix with prose`() {
        val source = PivotBlock.Source("kotlin", "val x = 1 // explication\n")

        val plan = TranslationPlanner.plan(article(source), "doc")

        assertTrue(plan.proseLeaves.isEmpty())
        assertEquals(1, plan.commentCount)
        val leaf = plan.codeComments.single()
        assertEquals("explication", leaf.comment.text)
        assertEquals("b0", leaf.codeBlockId)
    }

    @Test
    fun `technical fragments are skipped`() {
        val plan = TranslationPlanner.plan(article(PivotBlock.Paragraph(listOf(text("42")))), "doc")

        assertTrue(plan.proseLeaves.isEmpty())
    }

    @Test
    fun `an empty article yields an empty plan`() {
        val plan = TranslationPlanner.plan(article(), "doc")

        assertTrue(plan.isEmpty)
        assertEquals(0, plan.proseCount)
        assertEquals(0, plan.commentCount)
    }

    @Test
    fun `leaf ids are unique and deterministic`() {
        val art =
            article(
                PivotBlock.Paragraph(listOf(text("premier"), text("deuxieme"))),
                PivotBlock.Paragraph(listOf(text("troisieme"))),
            )

        val first = TranslationPlanner.plan(art, "doc")
        val second = TranslationPlanner.plan(art, "doc")

        assertEquals(first.proseLeaves.map { it.leafId }, second.proseLeaves.map { it.leafId })
        val uniqueIds = first.proseLeaves.map { it.leafId }.toSet()
        assertEquals(first.proseLeaves.size, uniqueIds.size)
    }
}
