// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.epub.EpubValidationMode
import education.cccp.document.pdf.PdfValidationMode
import education.cccp.document.security.IncludeGuardMode
import education.cccp.document.semantic.TableSemanticsMode
import education.cccp.document.validation.HtmlLinkLintMode
import education.cccp.document.validation.HtmlLinkLintResult
import education.cccp.document.validation.HtmlLinkLinter
import education.cccp.document.xref.XrefValidationMode
import org.asciidoctor.SafeMode
import org.gradle.api.Project

/** DOC-PRO-ARCH — validation, lint, a11y and semantic registrations. */
internal object DocumentValidationRegistrar {
    fun register(
        project: Project,
        ext: DocumentExtension,
    ) {
        registerValidateDocumentXref(project, ext)
        registerValidateDocumentEpub(project, ext)
        registerValidateDocumentPdf(project, ext)
        registerValidateDocument(project, ext)
        registerLintHtmlDocument(project, ext)
        registerReportDocumentAccessibility(project, ext)
        registerVerifyHtmlLinksTask(project, ext)
        registerCollectTableSemantics(project, ext)
        registerDiagnoseDocumentStructure(project, ext)
    }

    fun registerValidateDocumentPdf(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("validateDocumentPdf", ValidateDocumentPdfTask::class.java) { task ->
            task.group = "document"
            task.description =
                "Validates the PDF artifact produced by convertDocumentToPdf with PDFBox (structure, extractable text) and writes a JSON report. — DOC-PDF-CHECK"
            task.pdfFile.set(
                cliProp(project, "outputFileName")
                    .orElse("document")
                    .flatMap { name -> project.layout.buildDirectory.file("docs/document/$name.pdf") }
                    .map { it.asFile.absolutePath },
            )
            task.pdfCheck.set(cliProp(project, "pdfCheck").map { PdfValidationMode.valueOf(it.uppercase()) }.orElse(ext.converter.pdfCheck))
            // Pitfall S-233 #2 — mustRunAfter orders but never couples: the audit runs
            // after the PDF conversion when both are requested, but stays usable
            // standalone (no implicit dependence on the producer's outputFile).
            task.mustRunAfter("convertDocumentToPdf")
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/pdf-validation-report.json"))
        }
    }

    fun registerValidateDocumentEpub(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("validateDocumentEpub", ValidateDocumentEpubTask::class.java) { task ->
            task.group = "document"
            task.description = "Validates the EPUB artifact produced by convertDocumentToEpub with epubcheck and writes a JSON report. — DOC-EPUBCHECK"
            task.epubFile.set(
                cliProp(project, "outputFileName")
                    .orElse("document")
                    .flatMap { name -> project.layout.buildDirectory.file("docs/document/$name.epub") }
                    .map { it.asFile.absolutePath },
            )
            task.epubCheck.set(cliProp(project, "epubCheck").map { EpubValidationMode.valueOf(it.uppercase()) }.orElse(ext.converter.epubCheck))
            // Pitfall S-233 #2 — mustRunAfter orders but never couples: the audit runs
            // after the EPUB conversion when both are requested, but stays usable
            // standalone (no implicit dependence on the producer's outputFile).
            task.mustRunAfter("convertDocumentToEpub")
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/epub-validation-report.json"))
        }
    }

    fun registerValidateDocumentXref(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("validateDocumentXref", ValidateDocumentXrefTask::class.java) { task ->
            task.group = "document"
            task.description = "Validates AsciiDoc cross-references (<<id>> / xref:id[]) in the source and writes a JSON report. — DOC-XREF-VALIDATE"
            task.sourceFile.set(cliProp(project, "source").map { project.layout.projectDirectory.file(it) }.orElse(ext.source))
            task.xrefValidation.set(cliProp(project, "xrefValidation").map { XrefValidationMode.valueOf(it.uppercase()) }.orElse(ext.converter.xrefValidation))
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/xref-validation-report.json"))
        }
    }

    fun registerValidateDocument(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("validateDocument", ValidateDocumentTask::class.java) { task ->
            task.group = "document"
            task.description =
                "Composite pre-flight validation (include guard + xref + security policy + HTML link lint) of the AsciiDoc source, writes a consolidated JSON report. — DOC-VALIDATE-COMPOSITE + DOC-VALIDATE-HTML-LINT"
            task.sourceFile.set(cliProp(project, "source").map { project.layout.projectDirectory.file(it) }.orElse(ext.source))
            task.includeGuard.set(cliProp(project, "includeGuard").map { IncludeGuardMode.valueOf(it.uppercase()) }.orElse(ext.converter.includeGuard))
            task.xrefValidation.set(cliProp(project, "xrefValidation").map { XrefValidationMode.valueOf(it.uppercase()) }.orElse(ext.converter.xrefValidation))
            task.safeMode.set(cliProp(project, "safeMode").map { SafeMode.valueOf(it.uppercase()) }.orElse(ext.converter.safeMode))
            // Fourth guard (DOC-VALIDATE-HTML-LINT) — same knob as `lintHtmlDocument` :
            // converter { htmlLinkLint } + flat mirror + CLI `-Pdocument.htmlLinkLint`.
            task.htmlLinkLint.set(cliProp(project, "htmlLinkLint").map { HtmlLinkLintMode.valueOf(it.uppercase()) }.orElse(ext.converter.htmlLinkLint))
            // The rendered HTML audited by the fourth guard is the output of
            // convertDocumentToHtml. S-235 (Option B) : the path is derived from the
            // *same* `outputFileName` knob as the conversion (live since US-1), so a
            // customised output name is audited where it really lands (no more false
            // `<html-file-missing>` on the static convention). Still resolved from the
            // layout + knob — *never* from the producer's outputFile provider (no
            // implicit dependence, S-232 pitfall) — so `validateDocument` never
            // implicitly depends on the conversion. Ordering with the conversion is
            // expressed via mustRunAfter; an absent file yields a `<html-file-missing>` finding.
            task.htmlFilePath.set(
                cliProp(project, "outputFileName")
                    .orElse("document")
                    .flatMap { name -> project.layout.buildDirectory.file("docs/document/$name.html") }
                    .map { it.asFile.absolutePath },
            )
            task.mustRunAfter("convertDocumentToHtml")
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/document-validation-report.json"))
        }
    }

    fun registerLintHtmlDocument(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("lintHtmlDocument", LintHtmlDocumentTask::class.java) { task ->
            task.group = "document"
            task.description = "Lints the HTML document produced by convertDocumentToHtml for navigability (dead internal links). — DOC-HTML-LINT"
            task.dependsOn("convertDocumentToHtml")
            // S-235 (Option B) — derive the audited HTML from the same `outputFileName`
            // knob as the conversion (replaces the producer-provider read, which would
            // resolve the *stale* static name at configuration time and is exactly the
            // implicit-dependence shape rejected in S-232).
            task.htmlFile.set(
                cliProp(project, "outputFileName")
                    .orElse("document")
                    .flatMap { name -> project.layout.buildDirectory.file("docs/document/$name.html") },
            )
            // The linting mode is taken from the converter block (htmlLinkLint)
            task.htmlLinkLint.set(cliProp(project, "htmlLinkLint").map { HtmlLinkLintMode.valueOf(it.uppercase()) }.orElse(ext.converter.htmlLinkLint))
            // Session 233 — collectDocumentRetrieve declares `build/docs/document` as its
            // @OutputDirectory, which *covers* the document.html this task consumes
            // (@InputFile). When both run in the same build (bookPipeline / N3 chain),
            // Gradle requires an explicit ordering so the lint's input is not clobbered
            // by the collect snapshot. Semantics: the lint audits the fresh HTML, the
            // collect merely indexes artifacts — mustRunAfter (not dependsOn) keeps the
            // lint usable standalone (wired here because this registration runs after
            // registerBookPipeline).
            task.mustRunAfter("collectDocumentRetrieve", "convertDocumentToHtml")
        }
    }

    /**
     * DOC-A11Y / GBL-011-3 — writes the accessibility report consumed by
     * academy's `ProducerReportInspector`.
     *
     * The artifacts directory is scanned after the conversions (mustRunAfter,
     * never dependsOn: the report stays usable standalone). An absent directory
     * yields an empty report, never a configuration failure.
     */
    fun registerReportDocumentAccessibility(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("reportDocumentAccessibility", ReportDocumentAccessibilityTask::class.java) { task ->
            task.group = "document"
            task.description =
                "Writes the accessibility report (a11y-report.json) consumed by academy — DOC-A11Y / GBL-011-3"
            task.artifacts.from(project.layout.buildDirectory.dir("docs/document"))
            task.strict.set(cliProp(project, "a11yStrict").map { it.toBoolean() }.orElse(false))
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/a11y-report.json"))
            task.mustRunAfter(
                "convertDocumentToHtml",
                "convertDocumentToEpub",
                "convertDocumentToPdf",
                "assembleBook",
                "publishBookAllLanguages",
            )
        }
    }

    fun registerVerifyHtmlLinksTask(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("verifyHtmlLinks") { task ->
            task.group = "verification"
            task.description = "Verifies the internal links of the produced HTML document (optional, enabled by verification { htmlLinks.set(true) })."
            task.dependsOn("convertDocumentToHtml")
            task.doLast {
                // Only run if verification is enabled
                if (!ext.verification.htmlLinks.get()) {
                    return@doLast
                }
                // Get the HTML file from the convertDocumentToHtml task
                val htmlTask = project.tasks.named("convertDocumentToHtml", ConvertDocumentTask::class.java)
                val htmlFile =
                    htmlTask
                        .get()
                        .outputFile
                        .get()
                        .getAsFile()
                val html = htmlFile.readText()
                val result = HtmlLinkLinter.validate(html)
                when (result) {
                    is HtmlLinkLintResult.Valid -> {
                        project.logger.lifecycle("HTML link linting passed: no dead internal links found.")
                    }
                    is HtmlLinkLintResult.Invalid -> {
                        val invalid = result
                        val deadLinks = invalid.deadLinks.joinToString { "\"$it\"" }
                        val message = "HTML link linting failed: dead internal link(s) found: $deadLinks"
                        throw IllegalStateException(message)
                    }
                }
            }
        }
    }

    fun registerCollectTableSemantics(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("collectTableSemantics", CollectTableSemanticsTask::class.java) { task ->
            task.group = "document"
            task.description = "Lifts opt-in annotated AsciiDoc tables into typed records and exports table-semantics.json. — DOC-SEMANTIC-TABLE"
            task.sourceFile.set(cliProp(project, "source").map { project.layout.projectDirectory.file(it) }.orElse(ext.source))
            // D9 precedence — CLI `-Pdocument.tableSemantics` > DSL > default OFF.
            task.tableSemantics.set(
                cliProp(project, "tableSemantics")
                    .map { TableSemanticsMode.valueOf(it.uppercase()) }
                    .orElse(ext.semantic.tableSemantics),
            )
            // Schemas are a structured consumer declaration — DSL only (a CSV CLI
            // cannot express index/header/required columns). Mode stays CLI-overridable.
            task.schemas.set(ext.semantic.schemas)
            task.safeMode.set(cliProp(project, "safeMode").map { SafeMode.valueOf(it.uppercase()) }.orElse(ext.converter.safeMode))
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/table-semantics.json"))
        }
        // The report lands inside `collectDocumentRetrieve`'s @OutputDirectory
        // (build/docs/document) — same shape as the converters (S-233). Ordering
        // (never a coupling/dependsOn) keeps both usable standalone: when both
        // are requested, the collect snapshot indexes the fresh artifact.
        // NOTE: the `configure` MUST run at configuration time OUTSIDE the
        // `tasks.register` action (a nested `named(…).configure` in the register
        // action throws "NamedDomainObjectProvider.configure … cannot be executed
        // in the current context").
        project.tasks.named("collectDocumentRetrieve").configure { it.mustRunAfter("collectTableSemantics") }
    }

    fun registerDiagnoseDocumentStructure(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("diagnoseDocumentStructure", DiagnoseDocumentStructureTask::class.java) { task ->
            task.group = "document"
            task.description =
                "Reads the AsciiDoc source through the engine-neutral asciidoc-kernel reader (default asciidoctorj, opt-in asciidoc-kmp) and writes structure-diagnostics.json. — GBL-016 US-6"
            task.sourceFile.set(cliProp(project, "source").map { project.layout.projectDirectory.file(it) }.orElse(ext.source))
            task.readerEngine.set(cliProp(project, "readerEngine").orElse(ext.reader.engine))
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/structure-diagnostics.json"))
        }
        project.tasks.named("collectDocumentRetrieve").configure { it.mustRunAfter("diagnoseDocumentStructure") }
    }
}
