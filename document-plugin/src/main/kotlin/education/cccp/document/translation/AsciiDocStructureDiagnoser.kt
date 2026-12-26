// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

/**
 * US-4 DOC-TRANSLATION-PIPELINE — structural diagnostics for the AsciiDoc parser.
 *
 * The parser is permissive by design (OCR corpora contain prose that merely
 * looks like markup). This diagnoser is *conservative*: it only reports a block
 * that was explicitly opened and never closed, or a source attribute that is not
 * followed by a delimiter. A bare `----` in prose is not flagged (the parser
 * itself never opens a block on it), so valid articles stay diagnostic-free.
 *
 * Rules (measured on the cheroliv/FPA corpus):
 *  - `[source,…]` / `[plantuml,…]` followed by no `----` / `....` / `====`
 *    delimiter        → **ERROR** `source-without-delimiter`;
 *  - an opened source / table / admonition never closed → **ERROR**
 *    `unclosed-<kind>`;
 *  - a block attribute line with no closing `]` → **WARNING**
 *    `unterminated-attribute`.
 *
 * The S-105 indented `[source]` under a list item is a **valid** construct (the
 * parser now recognises it): it produces no diagnostic.
 *
 * Pure domain: no I/O, no Gradle, no LLM.
 */
public object AsciiDocStructureDiagnoser {
    private const val SNIPPET_MAX = 120

    private data class OpenBlock(
        val kind: String,
        val delimiter: Char,
        val line: Int,
    )

    public fun diagnose(lines: List<String>): List<ParseDiagnostic> {
        val diagnostics = mutableListOf<ParseDiagnostic>()
        var open: OpenBlock? = null
        var pendingSource = false
        var pendingAdmonition = false
        var inCommentBlock = false
        var i = 0

        while (i < lines.size) {
            val raw = lines[i]
            val trimmed = raw.trim()

            if (inCommentBlock) {
                if (trimmed == "////") inCommentBlock = false
                i++
                continue
            }
            if (trimmed == "////") {
                inCommentBlock = true
                i++
                continue
            }
            if (trimmed.startsWith("//")) {
                i++
                continue
            }

            if (open != null) {
                if (closes(open, trimmed)) open = null
                i++
                continue
            }

            if (isSourceAttribute(trimmed)) {
                if (!hasDelimiterAfter(lines, i + 1)) {
                    diagnostics +=
                        ParseDiagnostic(
                            line = i + 1,
                            construct = "source-without-delimiter",
                            expected = "un délimiteur '----' (ou '....' / '====') après l'attribut",
                            snippet = snippet(raw),
                        )
                }
                pendingSource = true
                i++
                continue
            }

            if (isAdmonitionAttribute(trimmed)) {
                pendingAdmonition = true
                i++
                continue
            }

            // Blank lines and block titles may sit between the attribute and the
            // delimiter; they keep the pending attribute alive.
            if ((pendingSource || pendingAdmonition) && (trimmed.isEmpty() || isBlockTitle(trimmed))) {
                i++
                continue
            }

            if (pendingSource && isDelimiter(trimmed)) {
                open = OpenBlock("source", trimmed.first(), i + 1)
                pendingSource = false
                i++
                continue
            }
            if (pendingAdmonition && trimmed == "====") {
                open = OpenBlock("admonition", '=', i + 1)
                pendingAdmonition = false
                i++
                continue
            }

            pendingSource = false
            pendingAdmonition = false

            when {
                trimmed == "|===" -> {
                    open = OpenBlock("table", '|', i + 1)
                }
                trimmed.startsWith("[") && !trimmed.endsWith("]") -> {
                    diagnostics +=
                        ParseDiagnostic(
                            line = i + 1,
                            construct = "block-attribute",
                            expected = "une ligne d'attribut fermée par ']'",
                            snippet = snippet(raw),
                            severity = ParseSeverity.WARNING,
                        )
                }
            }
            i++
        }

        if (open != null) {
            diagnostics +=
                ParseDiagnostic(
                    line = open.line,
                    construct = "unclosed-${open.kind}",
                    expected = "le délimiteur de fermeture du bloc ${open.kind}",
                    snippet = snippet(lines.getOrElse(open.line - 1) { "" }),
                )
        }
        return diagnostics
    }

    private fun closes(
        open: OpenBlock,
        trimmed: String,
    ): Boolean =
        when (open.kind) {
            "table" -> trimmed == "|==="
            "admonition" -> trimmed == "===="
            else -> isDelimiter(trimmed) && trimmed.first() == open.delimiter
        }

    private fun isSourceAttribute(line: String): Boolean {
        val closed = line.endsWith("]")
        return closed && (line.startsWith("[source") || line.startsWith("[plantuml"))
    }

    private fun isAdmonitionAttribute(line: String): Boolean {
        val closed = line.endsWith("]")
        return closed && ADMONITION_ATTRIBUTES.any { line.equals("[$it]", ignoreCase = true) }
    }

    private fun isBlockTitle(line: String): Boolean = line.startsWith(".") && !line.startsWith("..") && line.length > 1

    private fun isDelimiter(line: String): Boolean =
        line.length >= 4 &&
            (line.all { it == '-' } || line.all { it == '.' } || line.all { it == '=' })

    private fun hasDelimiterAfter(
        lines: List<String>,
        from: Int,
    ): Boolean {
        var i = from
        while (i < lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed.isEmpty() || isBlockTitle(trimmed)) {
                i++
                continue
            }
            return isDelimiter(trimmed)
        }
        return false
    }

    private fun snippet(line: String): String = line.trim().take(SNIPPET_MAX)

    private val ADMONITION_ATTRIBUTES =
        listOf("NOTE", "TIP", "IMPORTANT", "WARNING", "CAUTION")
}
