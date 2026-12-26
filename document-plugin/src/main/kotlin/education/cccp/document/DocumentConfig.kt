// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import java.io.File

/**
 * Document pipeline configuration.
 *
 * Ubiquitous language: a [DocumentConfig] describes how to transform a
 * [DocumentSource] into multi-format deliverables through AsciidoctorJ.
 *
 * - [source]: the input AsciiDoc file (read-only)
 * - [outputDir]: the output directory of generated files
 * - [formats]: the requested publication formats (HTML, PDF, EPUB, ...)
 * - [pdfTheme]: Asciidoctor PDF theme YML file (optional, DOC-10)
 * - [htmlStylesheet]: CSS stylesheet for the HTML output (optional, DOC-10)
 * - [enrichPlantUml]: enable PlantUML diagram embedding
 * - [enrichImages]: enable image embedding
 * - [enrichPassthrough]: preserve HTML passthrough blocks
 * - [theme]: visual theme applied during conversion (DOC-10)
 */
public data class DocumentConfig(
    val source: DocumentSource,
    val outputDir: File,
    val formats: List<DocumentFormat> = listOf(DocumentFormat.HTML),
    val pdfTheme: File? = null,
    val htmlStylesheet: File? = null,
    val enrichPlantUml: Boolean = false,
    val enrichImages: Boolean = false,
    val enrichPassthrough: Boolean = false,
    val theme: DocumentTheme = DocumentTheme(),
) {
    public fun outputFor(format: DocumentFormat): File = File(outputDir, "${source.name}.${format.extension}")

    public fun requiresEnrichment(): Boolean = enrichPlantUml || enrichImages || enrichPassthrough
}
