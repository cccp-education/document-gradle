// SPDX-License-Identifier: Apache-2.0
package document

/**
 * Publication format supported by AsciidoctorJ.
 *
 * Ubiquitous language: an AsciiDoc source document is converted to an output
 * [DocumentFormat] by an isolated Gradle task.
 */
enum class DocumentFormat(
    val backend: String,
    val extension: String,
) {
    HTML("html5", "html"),
    PDF("pdf", "pdf"),
    EPUB("epub3", "epub"),
    DOCBOOK("docbook5", "xml"),
    MANPAGE("manpage", "man"),
    ;

    companion object {
        val ALL: List<DocumentFormat> = entries.toList()
    }
}
