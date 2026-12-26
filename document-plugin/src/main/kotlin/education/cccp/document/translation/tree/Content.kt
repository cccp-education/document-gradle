// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.tree

import education.cccp.document.translation.PivotArticle
import education.cccp.document.translation.PivotBlock
import education.cccp.document.translation.PivotInline
import education.cccp.document.translation.TextTranslatableClassifier
import education.cccp.document.translation.fold

public data class Content(
    val pivot: PivotArticle,
) {
    public fun blocs(): List<PivotBlock> = pivot.blocks

    public fun inlineTexts(): List<PivotInline> = pivot.blocks.flatMap { inlineOf(it) }

    private fun inlineOf(block: PivotBlock): List<PivotInline> =
        block.fold(
            heading = { emptyList() },
            paragraph = { it.inline },
            listBlock = { it.items.flatten() },
            table = { it.header.flatten() + it.rows.flatten().flatten() },
            admonition = { it.blocks.flatMap { inner -> inlineOf(inner) } },
            source = { emptyList() },
            descriptionList = { it.items.flatMap { item -> item.term + item.definition } },
            blockMacro = { emptyList() },
            hr = { emptyList() },
        )

    public fun translatableSegments(): List<PivotInline> = inlineTexts().filter { it.translatable && TextTranslatableClassifier.isTranslatable(it.textValue()) }
}

private fun PivotInline.textValue(): String =
    when (this) {
        is PivotInline.Text -> text
        is PivotInline.Bold -> text
        is PivotInline.Code -> text
        is PivotInline.Link -> label
        is PivotInline.LineBreak -> "\n"
    }
