// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import java.io.File

/**
 * AsciiDoc source consumed by the document pipeline.
 *
 * Ubiquitous language: the [DocumentSource] is the input .adoc file, read
 * read-only (Rule 7 — DOCUMENT CONSUMES ASCIIDOC).
 * The source is never modified; only the generated file is produced.
 */
public data class DocumentSource(
    val file: File,
) {
    init {
        require(file.extension.equals("adoc", ignoreCase = true)) {
            "DocumentSource must be an .adoc file, got: ${file.name}"
        }
    }

    val name: String get() = file.nameWithoutExtension

    public fun readText(): String = file.readText()
}
