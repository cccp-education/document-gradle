// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.pdf

/**
 * Severity mode of the PDF structural validation (DOC-PDF-CHECK) — mirror of
 * [education.cccp.document.epub.EpubValidationMode] (STRICT/LENIENT/OFF, default OFF for
 * backward compatibility).
 */
public enum class PdfValidationMode {
    OFF,
    LENIENT,
    STRICT,
}
