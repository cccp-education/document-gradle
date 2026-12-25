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
public class ConverterDsl(
    public val safeMode: Property<SafeMode>,
    public val includeGuard: Property<IncludeGuardMode>,
    public val xrefValidation: Property<XrefValidationMode>,
    public val htmlLinkLint: Property<HtmlLinkLintMode>,
    public val epubCheck: Property<EpubValidationMode>,
    public val pdfCheck: Property<PdfValidationMode>,
)
