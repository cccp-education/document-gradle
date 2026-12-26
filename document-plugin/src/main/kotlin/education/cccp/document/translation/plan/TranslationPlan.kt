// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.plan

import education.cccp.document.translation.PivotArticle
import education.cccp.document.translation.PivotBlock
import education.cccp.document.translation.PivotInline
import education.cccp.document.translation.TextTranslatableClassifier
import education.cccp.document.translation.code.CodeComment
import education.cccp.document.translation.code.CodeTag
import education.cccp.document.translation.code.CodeTagFactory
import education.cccp.document.translation.code.CodeTagStatus

/**
 * US-3 DOC-TRANSLATION-PIPELINE — the deterministic translation plan (phase 2).
 *
 * The plan is the *auditable* list of exactly what leaves for the model. It is
 * built from the parsed [PivotArticle]: only translatable **prose leaves** and
 * the **comments** of `[source]` code blocks ([CodeTag]) can enter it. AsciiDoc
 * syntax, markup, code, URLs, anchors and `plantuml` blocks can never appear as
 * a prose leaf (the selection is type-driven).
 *
 * Pure domain: no LLM, no Gradle, no I/O.
 */
public enum class LeafKind {
    HEADING,
    PARAGRAPH,
    LIST_ITEM,
    TABLE_HEADER,
    TABLE_CELL,
    DESCRIPTION_TERM,
    DESCRIPTION_DEFINITION,
    BOLD,
    LINK_LABEL,
}

/** A translatable prose leaf. [leafId] is a stable, deterministic path. */
public data class ProseLeaf(
    val leafId: String,
    val text: String,
    val kind: LeafKind,
)

/** A translatable code comment, attached to the source block ([codeBlockId]). */
public data class CodeCommentLeaf(
    val codeBlockId: String,
    val comment: CodeComment,
)

public data class TranslationPlan(
    val documentId: String,
    val proseLeaves: List<ProseLeaf>,
    val codeComments: List<CodeCommentLeaf>,
) {
    init {
        require(documentId.isNotBlank()) { "documentId must not be blank" }
    }

    val proseCount: Int get() = proseLeaves.size

    val commentCount: Int get() = codeComments.size

    val isEmpty: Boolean get() = proseLeaves.isEmpty() && codeComments.isEmpty()
}

/**
 * Builds a [TranslationPlan] from an article. [documentId] identifies the plan
 * (typically the source path or title); the leaf paths are deterministic, so the
 * same article always yields the same plan.
 */
public object TranslationPlanner {
    public fun plan(
        article: PivotArticle,
        documentId: String,
        codeTagFactory: CodeTagFactory = CodeTagFactory(),
    ): TranslationPlan {
        val prose = mutableListOf<ProseLeaf>()
        val comments = mutableListOf<CodeCommentLeaf>()
        article.blocks.forEachIndexed { index, block ->
            visit(block, "b$index", codeTagFactory, prose, comments)
        }
        return TranslationPlan(documentId, prose, comments)
    }

    private fun visit(
        block: PivotBlock,
        path: String,
        codeTagFactory: CodeTagFactory,
        prose: MutableList<ProseLeaf>,
        comments: MutableList<CodeCommentLeaf>,
    ) {
        when (block) {
            is PivotBlock.Heading -> addProse(prose, "$path.text", block.text, LeafKind.HEADING)
            is PivotBlock.Paragraph -> collectInline(block.inline, path, LeafKind.PARAGRAPH, prose)
            is PivotBlock.ListBlock ->
                block.items.forEachIndexed { index, item ->
                    collectInline(item, "$path.i$index", LeafKind.LIST_ITEM, prose)
                }
            is PivotBlock.Table -> {
                block.header.forEachIndexed { index, cell ->
                    collectInline(cell, "$path.h$index", LeafKind.TABLE_HEADER, prose)
                }
                block.rows.forEachIndexed { rowIndex, row ->
                    row.forEachIndexed { cellIndex, cell ->
                        collectInline(cell, "$path.r${rowIndex}c$cellIndex", LeafKind.TABLE_CELL, prose)
                    }
                }
            }
            is PivotBlock.Admonition ->
                block.blocks.forEachIndexed { index, child ->
                    visit(child, "$path.a$index", codeTagFactory, prose, comments)
                }
            is PivotBlock.Source -> collectCodeComments(block, path, codeTagFactory, comments)
            is PivotBlock.DescriptionList ->
                block.items.forEachIndexed { index, item ->
                    collectInline(item.term, "$path.t$index", LeafKind.DESCRIPTION_TERM, prose)
                    collectInline(item.definition, "$path.d$index", LeafKind.DESCRIPTION_DEFINITION, prose)
                }
            is PivotBlock.BlockMacro -> Unit
            PivotBlock.Hr -> Unit
        }
    }

    private fun collectInline(
        inline: List<PivotInline>,
        pathBase: String,
        defaultKind: LeafKind,
        prose: MutableList<ProseLeaf>,
    ) {
        inline.forEachIndexed { index, item ->
            val leafId = "$pathBase.i$index"
            when (item) {
                is PivotInline.Text ->
                    if (item.translatable) addProse(prose, leafId, item.text, defaultKind)
                is PivotInline.Bold ->
                    if (item.translatable) addProse(prose, leafId, item.text, kindOf(defaultKind, LeafKind.BOLD))
                is PivotInline.Link ->
                    if (item.translatable) addProse(prose, leafId, item.label, kindOf(defaultKind, LeafKind.LINK_LABEL))
                is PivotInline.Code -> Unit
                PivotInline.LineBreak -> Unit
            }
        }
    }

    private fun kindOf(
        defaultKind: LeafKind,
        leafKind: LeafKind,
    ): LeafKind = if (defaultKind == LeafKind.PARAGRAPH) leafKind else defaultKind

    private fun addProse(
        prose: MutableList<ProseLeaf>,
        leafId: String,
        text: String,
        kind: LeafKind,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (!TextTranslatableClassifier.isTranslatable(trimmed)) return
        prose += ProseLeaf(leafId, text, kind)
    }

    private fun collectCodeComments(
        source: PivotBlock.Source,
        path: String,
        codeTagFactory: CodeTagFactory,
        comments: MutableList<CodeCommentLeaf>,
    ) {
        val tag: CodeTag = codeTagFactory.build(source)
        if (tag.status == CodeTagStatus.BROKEN || tag.status == CodeTagStatus.PRESERVED) return
        tag.comments
            .filter { it.translatable }
            .forEach { comment -> comments += CodeCommentLeaf(path, comment) }
    }
}
