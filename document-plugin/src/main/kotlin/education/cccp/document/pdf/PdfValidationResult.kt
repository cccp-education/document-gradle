// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.pdf

/**
 * Sealed result of a PDF structural validation (DOC-PDF-CHECK) — mirror of
 * [education.cccp.document.epub.EpubValidationResult].
 *
 * - [Valid] : the file loaded and every page carries extractable text.
 * - [Invalid] : the file is missing, corrupt, empty, or has textless pages;
 *   [issues] carries the sorted, deduplicated finding list.
 */
public sealed class PdfValidationResult {
    /** The finding list attached to a result (empty for [Valid]). */
    public abstract val issues: List<String>

    /** The PDF passed every structural check. */
    public object Valid : PdfValidationResult() {
        override val issues: List<String> = emptyList()
    }

    /** The PDF failed one or more structural checks. */
    public data class Invalid(
        override val issues: List<String>,
    ) : PdfValidationResult()
}
