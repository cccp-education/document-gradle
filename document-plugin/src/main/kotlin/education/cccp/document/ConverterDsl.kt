// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.epub.EpubValidationMode
import education.cccp.document.pdf.PdfValidationMode
import education.cccp.document.security.IncludeGuardMode
import education.cccp.document.validation.HtmlLinkLintMode
import education.cccp.document.xref.XrefValidationMode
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
