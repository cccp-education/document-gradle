// SPDX-License-Identifier: Apache-2.0
package document

import document.epub.EpubValidationMode
import document.pdf.PdfValidationMode
import document.security.IncludeGuardMode
import document.validation.HtmlLinkLintMode
import document.xref.XrefValidationMode
import org.asciidoctor.SafeMode
import org.gradle.api.provider.Property

/**
 * DSL block `converter { }` for conversion options.
 */
class ConverterDsl(
    val safeMode: Property<SafeMode>,
    val includeGuard: Property<IncludeGuardMode>,
    val xrefValidation: Property<XrefValidationMode>,
    val htmlLinkLint: Property<HtmlLinkLintMode>,
    val epubCheck: Property<EpubValidationMode>,
    val pdfCheck: Property<PdfValidationMode>,
)
