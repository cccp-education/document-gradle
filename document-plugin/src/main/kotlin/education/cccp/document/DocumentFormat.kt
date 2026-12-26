// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

/**
 * Publication format supported by AsciidoctorJ.
 *
 * Ubiquitous language: an AsciiDoc source document is converted to an output
 * [DocumentFormat] by an isolated Gradle task.
 */
public enum class DocumentFormat(
    public val backend: String,
    public val extension: String,
) {
    HTML("html5", "html"),
    PDF("pdf", "pdf"),
    EPUB("epub3", "epub"),
    DOCBOOK("docbook5", "xml"),
    MANPAGE("manpage", "man"),
    ;

    public companion object {
        public val ALL: List<DocumentFormat> = entries.toList()
    }
}
