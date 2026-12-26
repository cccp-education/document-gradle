// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.generation

/**
 * AsciiDoc validator — pure functions, no LLM and no I/O.
 *
 * A valid AsciiDoc document starts with a level-0 title: `= Title`.
 * This rule is the minimal workspace convention (TAXONOMIE_WORKSPACE.adoc).
 *
 * Used by [DocumentGenerationGraph] (`validateAsciiDoc` node) to validate the
 * LLM output before accepting it as the final document.
 */
public object AsciiDocValidator {
    private val level0TitleRegex = Regex("(?m)^\\s*=\\s+.+")

    /**
     * An AsciiDoc document is valid if it contains at least one level-0 title.
     */
    public fun isValid(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        return level0TitleRegex.containsMatchIn(trimmed)
    }
}
