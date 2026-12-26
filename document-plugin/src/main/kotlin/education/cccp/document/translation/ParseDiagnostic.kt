// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

/**
 * US-4 DOC-TRANSLATION-PIPELINE — a structured parsing diagnostic.
 *
 * The historical parser never failed: an unrecognised construct silently fell
 * through to a paragraph, so a malformed article produced a wrong AST before any
 * translation. `parseStrict` reports the construct, the expected grammar and a
 * bounded snippet instead; the parsing-repair phase (US-5) only runs on an
 * [ParseSeverity.ERROR].
 *
 * Pure value object: no I/O, no Gradle, no LLM.
 */
public enum class ParseSeverity { WARNING, ERROR }

public data class ParseDiagnostic(
    val line: Int,
    val construct: String,
    val expected: String,
    val snippet: String,
    val severity: ParseSeverity = ParseSeverity.ERROR,
)

/**
 * The result of a strict parse.
 *
 * [Parsed] may still carry [WARNING] diagnostics (the tree is usable);
 * [Failed] means at least one [ERROR] was raised, so no leaf selection or
 * translation may run until the tree is repaired.
 */
public sealed interface ParseOutcome {
    public data class Parsed(
        val article: PivotArticle,
        val diagnostics: List<ParseDiagnostic> = emptyList(),
    ) : ParseOutcome

    public data class Failed(
        val diagnostics: List<ParseDiagnostic>,
    ) : ParseOutcome
}
