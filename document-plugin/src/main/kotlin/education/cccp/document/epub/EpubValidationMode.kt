// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.epub

/**
 * Severity of the EPUB validation gate (DOC-EPUBCHECK). Mirrors
 * [education.cccp.document.xref.XrefValidationMode] / [education.cccp.document.validation.HtmlLinkLintMode].
 */
public enum class EpubValidationMode {
    /** No-op (default, backward-compatible). */
    OFF,

    /** Log warnings on EPUB issues, write the report, keep the build green. */
    LENIENT,

    /** Fail the build (fail-fast) when the EPUB does not conform. */
    STRICT,
}
