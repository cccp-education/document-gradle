// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

public interface ArticleRenderer {
    public fun render(article: PivotArticle): String
}

public class AsciiDocRenderer : ArticleRenderer {
    override fun render(article: PivotArticle): String {
        val sb = StringBuilder()
        renderFrontmatter(article.frontmatter, sb)
        article.blocks.forEachIndexed { i, block ->
            if (i > 0 || article.blocks.size > 1) sb.appendLine()
            renderBlock(block, sb)
        }
        return sb.toString()
    }

    /**
     * Renders a *body fragment* — pivot blocks with no document header — as
     * AsciiDoc. Unlike [render], no frontmatter is emitted and no leading blank
     * line is produced, so a book page body round-trips cleanly.
     *
     * EPIC DOC-BOOK-TRANSLATE — US-1: [education.cccp.document.BookTranslator] translates a
     * page body and needs the fragment back, not a full article.
     */
    public fun renderBlocks(blocks: List<PivotBlock>): String {
        val sb = StringBuilder()
        blocks.forEachIndexed { i, block ->
            if (i > 0) sb.appendLine()
            renderBlock(block, sb)
        }
        return sb.toString().trimEnd()
    }

    private fun renderFrontmatter(
        fm: PivotFrontmatter,
        sb: StringBuilder,
    ) {
        sb.appendLine("title=${fm.title}")
        sb.appendLine("date=${fm.date}")
        sb.appendLine("type=${fm.type}")
        sb.appendLine("status=${fm.status}")
        if (fm.author.isNotEmpty()) sb.appendLine("author=${fm.author}")
        fm.jbakeAttributes.forEach { (k, v) -> sb.appendLine("jbake-$k=$v") }
        fm.asciidocAttributes.forEach { (k, v) -> sb.appendLine("$k=$v") }
        sb.appendLine("~~~~~~")
    }

    private fun renderBlock(
        block: PivotBlock,
        sb: StringBuilder,
    ) {
        block.fold(
            heading = { renderHeading(it, sb) },
            paragraph = { renderParagraph(it, sb) },
            listBlock = { renderList(it, sb) },
            table = { renderTable(it, sb) },
            admonition = { renderAdmonition(it, sb) },
            source = { renderSource(it, sb) },
            descriptionList = { renderDescriptionList(it, sb) },
            blockMacro = { renderBlockMacro(it, sb) },
            hr = { sb.appendLine("---") },
        )
    }

    private fun renderHeading(
        h: PivotBlock.Heading,
        sb: StringBuilder,
    ) {
        val prefix = "=".repeat(h.level)
        sb.appendLine("$prefix ${h.text}")
    }

    private fun renderParagraph(
        p: PivotBlock.Paragraph,
        sb: StringBuilder,
    ) {
        val lines = splitParagraphLines(p.inline)
        for ((idx, line) in lines.withIndex()) {
            if (idx < lines.size - 1) {
                sb.appendLine("$line +")
            } else {
                sb.appendLine(line)
            }
        }
    }

    private fun splitParagraphLines(inlines: List<PivotInline>): List<String> {
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        for (inline in inlines) {
            when (inline) {
                is PivotInline.LineBreak -> {
                    lines.add(current.toString().trimEnd())
                    current.clear()
                }
                else -> current.append(renderInline(inline))
            }
        }
        if (current.isNotEmpty() || lines.isEmpty()) {
            lines.add(current.toString().trimEnd())
        }
        return lines
    }

    private fun renderList(
        list: PivotBlock.ListBlock,
        sb: StringBuilder,
    ) {
        for ((idx, item) in list.items.withIndex()) {
            val prefix = if (list.ordered) "${idx + 1}. " else "* "
            val line = item.joinToString("") { renderInline(it) }
            sb.appendLine("$prefix$line")
        }
    }

    private fun renderTable(
        table: PivotBlock.Table,
        sb: StringBuilder,
    ) {
        val attributes = mutableListOf<String>()
        table.cols?.let { attributes += "cols=\"$it\"" }
        if (table.headerOption) attributes += "options=\"header\""
        if (attributes.isNotEmpty()) sb.appendLine("[${attributes.joinToString(",")}]")
        sb.appendLine("|===")
        if (table.header.isNotEmpty()) {
            sb.appendLine(
                table.header.joinToString(" ") { cells ->
                    cells.joinToString("") { renderInline(it) }.let { "|$it" }
                },
            )
        }
        if (table.rows.isNotEmpty()) {
            sb.appendLine()
        }
        for (row in table.rows) {
            sb.appendLine(
                row.joinToString(" ") { cells ->
                    cells.joinToString("") { renderInline(it) }.let { "|$it" }
                },
            )
        }
        sb.appendLine("|===")
    }

    private fun renderAdmonition(
        adm: PivotBlock.Admonition,
        sb: StringBuilder,
    ) {
        sb.appendLine("[${adm.kind}]")
        sb.appendLine("====")
        for (block in adm.blocks) {
            renderBlock(block, sb)
        }
        if (adm.blocks.none { it is PivotBlock.Hr }) {
            sb.appendLine("====")
        } else {
            sb.appendLine("====")
        }
    }

    private fun renderSource(
        src: PivotBlock.Source,
        sb: StringBuilder,
    ) {
        // S-095 — a Markdown fence (```) is stored as the block header by the
        // parser. Re-emitting that fence AND the `----` AsciiDoc delimiters
        // produced an unclosed fence (` ``` ` then `----` … `----`), so the next
        // parse swallowed the rest of the article (measured zh/0122: 134 source
        // blocks rendered back as 31). Always render a canonical AsciiDoc source
        // block; the language is already parsed.
        if (src.header.isNotEmpty() && !src.header.trimStart().startsWith("```")) {
            sb.appendLine(src.header)
        } else {
            val lang = if (src.language.isNotEmpty()) ",${src.language}" else ""
            sb.appendLine("[source$lang]")
        }
        sb.appendLine("----")
        sb.appendLine(src.content)
        sb.appendLine("----")
    }

    private fun renderDescriptionList(
        dl: PivotBlock.DescriptionList,
        sb: StringBuilder,
    ) {
        for (item in dl.items) {
            val term = item.term.joinToString("") { renderInline(it) }
            val def = item.definition.joinToString("") { renderInline(it) }
            sb.appendLine("$term:: $def")
        }
    }

    private fun renderBlockMacro(
        macro: PivotBlock.BlockMacro,
        sb: StringBuilder,
    ) {
        // DOC-TOC-MACRO (S-107) — `toc::[]` has an empty target: the brackets are
        // mandatory (`toc::` alone is not the macro). Always emit them when the
        // target is empty, otherwise the round-trip loses the table of contents.
        val attrs = if (macro.attributes.isNotEmpty() || macro.target.isEmpty()) "[${macro.attributes}]" else ""
        sb.appendLine("${macro.name}::${macro.target}$attrs")
    }

    private fun renderInline(inline: PivotInline): String =
        when (inline) {
            is PivotInline.Text -> inline.text
            is PivotInline.Bold -> "**${inline.text}**"
            is PivotInline.Code -> "`${inline.text}`"
            is PivotInline.Link -> {
                if (inline.url.startsWith("http://") || inline.url.startsWith("https://")) {
                    "${inline.url}[${inline.label}]"
                } else {
                    "link:${inline.url}[${inline.label}]"
                }
            }
            is PivotInline.LineBreak -> ""
        }
}
