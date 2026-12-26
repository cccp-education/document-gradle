// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.epub

import java.io.File

/**
 * Port of the EPUB validation domain (DOC-EPUBCHECK) — Gradle-free, pure.
 *
 * The adapter ([education.cccp.document.epub.LibEpubCheckAdapter]) bridges the real
 * `org.w3c:epubcheck` library; unit tests inject a plain fake. The port is
 * stateless: it must be reusable across calls (Ink Economy Law — a pure
 * deterministic function of the file).
 */
public fun interface EpubCheckRunner {
    /**
     * Validates [file] (an EPUB binary) and returns the [EpubValidationResult].
     * Implementations must not throw for a non-conforming file — a failed
     * validation is an [EpubValidationResult.Invalid], not an exception.
     */
    public fun validate(file: File): EpubValidationResult
}
