// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

public sealed class PivotBlock {
    public abstract val translatable: Boolean

    public data class Heading(
        val level: Int,
        val text: String,
        override val translatable: Boolean,
    ) : PivotBlock()

    public data class Paragraph(
        val inline: List<PivotInline>,
    ) : PivotBlock() {
        override val translatable: Boolean
            get() = inline.any { it.translatable }
    }

    public data class ListBlock(
        val ordered: Boolean,
        val items: List<List<PivotInline>>,
    ) : PivotBlock() {
        override val translatable: Boolean
            get() = items.flatten().any { it.translatable }
    }

    public data class Table(
        val cols: String?,
        val header: List<List<PivotInline>>,
        val rows: List<List<List<PivotInline>>>,
        /**
         * DOC-TABLE-OPTIONS (S-085) — the AsciiDoc `options="header"` (or
         * `%header`) attribute was present on the source table. The renderer must
         * emit it again: without it every translated table loses its header row
         * (measured: 315 `table-options-lost` defects across the 21 variants).
         */
        val headerOption: Boolean = false,
    ) : PivotBlock() {
        override val translatable: Boolean
            get() = (header.flatten() + rows.flatten().flatten()).any { it.translatable }
    }

    public data class Admonition(
        val kind: String,
        val blocks: List<PivotBlock>,
    ) : PivotBlock() {
        override val translatable: Boolean
            get() = blocks.any { it.translatable }
    }

    public data class Source(
        val language: String,
        val content: String,
        val header: String = "",
    ) : PivotBlock() {
        override val translatable: Boolean = false
    }

    public data class DescriptionList(
        val items: List<DescriptionItem>,
    ) : PivotBlock() {
        override val translatable: Boolean
            get() = items.any { it.translatable }
    }

    public data class BlockMacro(
        val name: String,
        val target: String,
        val attributes: String = "",
    ) : PivotBlock() {
        override val translatable: Boolean = false
    }

    public data object Hr : PivotBlock() {
        override val translatable: Boolean = false
    }
}

public data class DescriptionItem(
    val term: List<PivotInline>,
    val definition: List<PivotInline>,
) {
    val translatable: Boolean
        get() = term.any { it.translatable } || definition.any { it.translatable }
}

public sealed class PivotInline {
    public abstract val translatable: Boolean

    public data class Text(
        val text: String,
        override val translatable: Boolean,
    ) : PivotInline()

    public data class Bold(
        val text: String,
        override val translatable: Boolean,
    ) : PivotInline()

    public data class Code(
        val text: String,
        override val translatable: Boolean = false,
    ) : PivotInline()

    public data class Link(
        val url: String,
        val label: String,
        override val translatable: Boolean,
    ) : PivotInline()

    public data object LineBreak : PivotInline() {
        override val translatable: Boolean = false
    }
}

public data class PivotFrontmatter(
    val title: String,
    val date: String,
    val type: String,
    val status: String,
    val author: String = "",
    val jbakeAttributes: Map<String, String> = emptyMap(),
    val asciidocAttributes: Map<String, String> = emptyMap(),
) {
    val isJbakeNative: Boolean get() = jbakeAttributes.isNotEmpty() || author.isNotEmpty()
}

public data class PivotArticle(
    val frontmatter: PivotFrontmatter,
    val blocks: List<PivotBlock>,
)
