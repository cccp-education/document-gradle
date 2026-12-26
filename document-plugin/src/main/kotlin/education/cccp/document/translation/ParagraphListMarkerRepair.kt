// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

/**
 * DOC-PARAGRAPH-LIST-REPAIR — a translated paragraph that the model reformatted
 * as an AsciiDoc list must not corrupt the article.
 *
 * Measured on cheroliv.com (S-107): the prose provider turned some paragraphs
 * into bullet/numbered lists (`* …` or `1. …`) while the source block was a
 * plain paragraph. The structure guard correctly refused to persist such a
 * variant (block kind drift `paragraph` -> `list:false`/`list:true`), so the
 * whole article was lost for the language (two articles per lot, e.g. `tr`
 * `0117`/`0112`).
 *
 * The corruption is purely textual: the model introduced a list marker at the
 * start of a line. When the source paragraph carries no list marker, the repair
 * strips the introduced markers deterministically (Ink Economy: no metered
 * retry, no content loss). A paragraph that legitimately starts with a marker
 * is never touched, and non-text inlines (bold, code, links, line breaks) are
 * preserved byte-for-byte.
 */
internal object ParagraphListMarkerRepair {
    /** AsciiDoc markers the parser recognises: `* ` / `** ` / `*** `, `. `, `1. `. */
    private val LINE_START_MARKER =
        Regex("^([ \\t]*)(?:\\*{1,3}[ \\t]+|\\.[ \\t]+|\\d+\\.[ \\t]+)")

    private val ANY_LINE_START_MARKER =
        Regex("(?m)^[ \\t]*(?:\\*{1,3}[ \\t]+|\\.[ \\t]+|\\d+\\.[ \\t]+)")

    /**
     * @param translated the translated paragraph inlines.
     * @return the translated inlines with any marker at a real line start
     *   removed. An indented list continuation is parsed by [AsciiDocParser] as
     *   a paragraph (its marker is preceded by whitespace), so it also reaches
     *   this repair: stripping the marker keeps the parsed block kind a
     *   paragraph instead of re-rendering it as a list and corrupting the
     *   structure guard.
     */
    fun repair(translated: List<PivotInline>): List<PivotInline> {
        if (translated.none { it.hasLineStartMarker() }) return translated
        var atLineStart = true
        return translated.map { inline ->
            when (inline) {
                is PivotInline.Text -> {
                    val repaired = stripMarkers(inline.text, atLineStart)
                    atLineStart = repaired.endsWith("\n")
                    inline.copy(text = repaired)
                }
                is PivotInline.LineBreak -> {
                    atLineStart = true
                    inline
                }
                else -> {
                    atLineStart = false
                    inline
                }
            }
        }
    }

    private fun stripMarkers(
        text: String,
        atLineStart: Boolean,
    ): String {
        val parts = text.split("\n")
        val rebuilt = StringBuilder()
        parts.forEachIndexed { index, part ->
            if (index > 0) rebuilt.append('\n')
            val startsLine = index > 0 || atLineStart
            rebuilt.append(if (startsLine) LINE_START_MARKER.replace(part, "$1") else part)
        }
        return rebuilt.toString()
    }

    private fun PivotInline.hasLineStartMarker(): Boolean =
        when (this) {
            is PivotInline.Text -> ANY_LINE_START_MARKER.containsMatchIn(text)
            is PivotInline.Bold -> ANY_LINE_START_MARKER.containsMatchIn(text)
            else -> false
        }
}
