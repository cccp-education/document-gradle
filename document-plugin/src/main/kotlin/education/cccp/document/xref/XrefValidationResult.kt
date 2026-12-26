// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.xref

/**
 * Outcome of a cross-reference validation over an AsciiDoc document.
 *
 * Ink Economy Law: the result is a pure immutable value, fully determined by the
 * document text — no I/O, no Gradle dependency, fully unit-testable in isolation.
 */
public sealed class XrefValidationResult {
    /** Every referenced anchor resolves to a defined anchor. */
    public data object Valid : XrefValidationResult()

    /**
     * At least one referenced anchor has no matching definition.
     *
     * @param missing the sorted list of unresolved reference ids (deduplicated)
     */
    public data class Invalid(
        val missing: List<String>,
    ) : XrefValidationResult()
}
