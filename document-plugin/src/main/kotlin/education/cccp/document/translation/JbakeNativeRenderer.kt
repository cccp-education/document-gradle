// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

public class JbakeNativeRenderer : ArticleRenderer {
    override fun render(article: PivotArticle): String {
        val sb = StringBuilder()
        renderJbakeHeader(article.frontmatter, sb)
        article.blocks.forEachIndexed { i, block ->
            if (i > 0 || article.blocks.size > 1) sb.appendLine()
            renderBlock(block, sb)
        }
        return sb.toString().trimEnd()
    }

    private fun renderJbakeHeader(
        fm: PivotFrontmatter,
        sb: StringBuilder,
    ) {
        sb.appendLine("= ${fm.title}")
        if (fm.author.isNotEmpty()) {
            sb.appendLine("@${fm.author}")
        }
        if (fm.date.isNotEmpty()) {
            sb.appendLine(fm.date)
        }
        val attrs = fm.jbakeAttributes.toMutableMap()
        if (fm.title.isNotEmpty()) attrs["title"] = fm.title
        if (fm.type.isNotEmpty()) attrs["type"] = fm.type
        if (fm.status.isNotEmpty()) attrs["status"] = fm.status
        if (fm.date.isNotEmpty()) attrs["date"] = fm.date

        val orderedKeys = listOf("title", "tags", "type", "status", "date", "summary")
        val rendered = mutableSetOf<String>()
        for (key in orderedKeys) {
            attrs[key]?.let { value ->
                sb.appendLine(":jbake-$key: $value")
                rendered.add(key)
            }
        }
        for ((key, value) in attrs) {
            if (key !in rendered) {
                sb.appendLine(":jbake-$key: $value")
            }
        }
        for ((key, value) in fm.asciidocAttributes) {
            sb.appendLine(":$key: $value")
        }
        sb.appendLine()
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
        sb.appendLine("====")
    }

    private fun renderSource(
        src: PivotBlock.Source,
        sb: StringBuilder,
    ) {
        // S-095 — same fence-header trap as AsciiDocRenderer: a markdown fence is
        // stored as the header and must not be re-emitted between `----`
        // delimiters (it produced an unclosed fence, zh/0122 rendered 31 blocks
        // instead of 134).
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
        val attrs = if (macro.attributes.isNotEmpty()) "[${macro.attributes}]" else ""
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
