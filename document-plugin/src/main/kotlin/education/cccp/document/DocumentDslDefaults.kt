// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.batch.BatchDsl
import education.cccp.document.epub.EpubValidationMode
import education.cccp.document.pdf.PdfValidationMode
import education.cccp.document.security.IncludeGuardMode
import education.cccp.document.semantic.SemanticTableSchema
import education.cccp.document.semantic.TableSemanticsMode
import education.cccp.document.template.TemplateDsl
import education.cccp.document.translation.TranslationDsl
import education.cccp.document.translation.validation.PlantUmlValidationConfig
import education.cccp.document.translation.validation.TableValidationConfig
import education.cccp.document.validation.HtmlLinkLintMode
import education.cccp.document.xref.XrefValidationMode
import org.asciidoctor.SafeMode
import org.gradle.api.Project

/** DOC-PRO-ARCH — DSL defaults and nested-block wiring extracted from DocumentPlugin.apply. */
internal fun configureDocumentDsl(
    project: Project,
    ext: DocumentExtension,
) {
    // Conventions (defauts)
    ext.outputDir.convention(project.layout.buildDirectory.dir("docs/document"))
    ext.formats.convention(listOf(DocumentFormat.HTML))
    ext.llmMode.convention("ollama")

    // DOC-12 — Initialise the nested DSL blocks via ObjectFactory so the
    // concrete `val` properties resolve in the Kotlin DSL.
    ext.initNested(
        enrich =
            DocumentEnrichDsl(
                plantuml = project.objects.property(Boolean::class.java),
                images = project.objects.property(Boolean::class.java),
                passthrough = project.objects.property(Boolean::class.java),
            ),
        outputs =
            DocumentOutputsDsl(
                html = project.objects.property(Boolean::class.java),
                pdf = project.objects.property(Boolean::class.java),
                epub = project.objects.property(Boolean::class.java),
                docbook = project.objects.property(Boolean::class.java),
                manpage = project.objects.property(Boolean::class.java),
            ),
        metadata =
            DocumentMetadataDsl(
                title = project.objects.property(String::class.java),
                author = project.objects.property(String::class.java),
                language = project.objects.property(String::class.java),
            ),
        releaseNotes =
            ReleaseNotesDsl(
                fromTag = project.objects.property(String::class.java),
                toTag = project.objects.property(String::class.java),
                version = project.objects.property(String::class.java),
                includeDownloads = project.objects.property(Boolean::class.java),
                rendererType = project.objects.property(String::class.java),
                categories = project.objects.mapProperty(String::class.java, String::class.java),
                llmMode = project.objects.property(String::class.java),
            ),
        book =
            BookDsl(
                pagesDir = project.objects.directoryProperty(),
                photosDir = project.objects.directoryProperty(),
                title = project.objects.property(String::class.java),
                author = project.objects.property(String::class.java),
                tocFile = project.objects.fileProperty(),
                pdfsDir = project.objects.directoryProperty(),
                validationMode = project.objects.property(ValidationMode::class.java),
                matterPolicy = project.objects.property(MatterPolicyMode::class.java),
                matterBreaks = project.objects.property(Boolean::class.java),
                navigation = project.objects.property(Boolean::class.java),
                sourceLanguage = project.objects.property(String::class.java),
                targetLanguage = project.objects.property(String::class.java),
                translateToAll = project.objects.property(Boolean::class.java),
                targetLanguages = project.objects.listProperty(String::class.java),
                publishFormats = project.objects.listProperty(String::class.java),
                includeSource = project.objects.property(Boolean::class.java),
            ),
        template =
            TemplateDsl(
                templateFile = project.objects.property(String::class.java),
                variables = project.objects.mapProperty(String::class.java, String::class.java),
                failOnMissingVariable = project.objects.property(Boolean::class.java),
                outputFileName = project.objects.property(String::class.java),
            ),
        batch =
            BatchDsl(
                sourceDir = project.objects.property(String::class.java),
                outputDir = project.objects.property(String::class.java),
                formats = project.objects.listProperty(String::class.java),
                recursive = project.objects.property(Boolean::class.java),
            ),
        translation =
            TranslationDsl(
                sourceLanguage = project.objects.property(String::class.java),
                targetLanguage = project.objects.property(String::class.java),
                sourceFile = project.objects.property(String::class.java),
                outputFileName = project.objects.property(String::class.java),
                llmMode = project.objects.property(String::class.java),
                batchSourceDir = project.objects.property(String::class.java),
                batchOutputDir = project.objects.property(String::class.java),
                batchExcludePaths = project.objects.property(String::class.java),
                tableValidation =
                    TableValidationConfig(
                        mode = project.objects.property(String::class.java),
                    ),
                plantUmlValidation =
                    PlantUmlValidationConfig(
                        mode = project.objects.property(String::class.java),
                    ),
            ),
        converter =
            ConverterDsl(
                safeMode = project.objects.property(SafeMode::class.java),
                includeGuard = project.objects.property(IncludeGuardMode::class.java),
                xrefValidation = project.objects.property(XrefValidationMode::class.java),
                htmlLinkLint = project.objects.property(HtmlLinkLintMode::class.java),
                epubCheck = project.objects.property(EpubValidationMode::class.java),
                pdfCheck = project.objects.property(PdfValidationMode::class.java),
            ),
        verification = VerificationDsl(project.objects.property(Boolean::class.java)),
        semantic =
            SemanticDsl(
                tableSemantics = project.objects.property(TableSemanticsMode::class.java),
                schemas = project.objects.listProperty(SemanticTableSchema::class.java),
            ),
        reader = ReaderDsl(project.objects.property(String::class.java)),
    )

    // DOC-12 — Nested DSL block conventions (unified document { }).
    ext.enrich.plantuml.convention(false)
    ext.enrich.images.convention(false)
    ext.enrich.passthrough.convention(false)
    ext.outputs.html.convention(true)
    ext.outputs.pdf.convention(false)
    ext.outputs.epub.convention(false)
    ext.outputs.docbook.convention(false)
    ext.outputs.manpage.convention(false)
    ext.metadata.title.convention("Untitled Document")
    ext.metadata.author.convention("Unknown Author")
    ext.metadata.language.convention("fr")
    // DOC-8 — releaseNotes DSL conventions
    ext.releaseNotes.toTag.convention("HEAD")
    ext.releaseNotes.includeDownloads.convention(true)
    // DOC-8.2 — rendererType null by default (generator falls back to asciidoc)
    ext.releaseNotes.rendererType.convention("asciidoc")
    ext.releaseNotes.categories.convention(emptyMap())
    // DOC-8.4 — llmMode default ollama (only used when rendererType = ollama-asciidoc)
    ext.releaseNotes.llmMode.convention("ollama")
    // DOC-12 extension — book pipeline defaults live on the nested book { } block.
    ext.book.title.convention("Untitled Book")
    ext.book.author.convention("Unknown Author")
    // DOC-BOOK-TRANSLATE — source `fr`, target blank (= no translation, opt-in)
    ext.book.sourceLanguage.convention("fr")
    ext.book.targetLanguage.convention("")
    // DOC-BOOK-MULTILANG — opt-in multi-language knobs (default off / empty)
    ext.book.translateToAll.convention(false)
    ext.book.targetLanguages.convention(emptyList())
    // DOC-BOOK-PUBLISH — opt-in publication fan-out (default empty = no-op)
    ext.book.publishFormats.convention(emptyList())
    // DOC-BOOK-PUBLISH (US-5) — the source book is opt-in (off by default)
    ext.book.includeSource.convention(false)
    // DOC-13 — template DSL conventions
    ext.template.failOnMissingVariable.convention(true)
    ext.template.outputFileName.convention("document")
    ext.template.variables.convention(emptyMap())
    ext.batch.formats.convention(listOf("html"))
    ext.batch.recursive.convention(true)
    ext.translation.sourceLanguage.convention("fr")
    ext.translation.targetLanguage.convention("en")
    ext.translation.llmMode.convention("ollama")
    ext.translation.batchSourceDir.convention("")
    ext.translation.batchOutputDir.convention("")
    ext.translation.batchExcludePaths.convention("")
    ext.translation.outputFileName.convention("document")
    ext.translation.tableValidation.mode
        .convention("LENIENT")
    ext.translation.plantUmlValidation.mode
        .convention("LENIENT")
    // DOC-PRO-SECURITY (P0-3) — secure defaults: SAFE safe-mode + LENIENT include
    // audit; untrusted-input conversions can harden further (SERVER/STRICT) or
    // explicitly opt out (safeMode = UNSAFE, includeGuard = OFF).
    ext.converter.safeMode.convention(SafeMode.SAFE)
    ext.converter.includeGuard.convention(IncludeGuardMode.LENIENT)
    // DOC-XREF-VALIDATE — xrefValidation default OFF (backward-compatible)
    ext.converter.xrefValidation.convention(XrefValidationMode.OFF)
    // DOC-HTML-LINT — htmlLinkLint default OFF (backward-compatible)
    ext.converter.htmlLinkLint.convention(HtmlLinkLintMode.OFF)
    // DOC-EPUBCHECK — epubCheck default OFF (backward-compatible)
    ext.converter.epubCheck.convention(EpubValidationMode.OFF)
    // DOC-PDF-CHECK — pdfCheck default OFF (backward-compatible)
    ext.converter.pdfCheck.convention(PdfValidationMode.OFF)
    // Verification DSL conventions
    ext.verification.htmlLinks.convention(false)
    // EPIC DOC-SEMANTIC-TABLE — semantic table lifting OFF by default
    ext.semantic.tableSemantics.convention(TableSemanticsMode.OFF)
    ext.semantic.schemas.convention(emptyList())
    // GBL-016 US-6 — neutral AsciiDoc reader: reference engine default, KMP opt-in.
    ext.reader.engine.convention("asciidoctorj")

    // DOC-12 — Mirror outputs flags back into the legacy formats list so the
    // existing conversion tasks remain single-source-of-truth.
    ext.formats.convention(
        project.provider {
            buildList {
                if (ext.outputs.html.get()) add(DocumentFormat.HTML)
                if (ext.outputs.pdf.get()) add(DocumentFormat.PDF)
                if (ext.outputs.epub.get()) add(DocumentFormat.EPUB)
                if (ext.outputs.docbook.get()) add(DocumentFormat.DOCBOOK)
                if (ext.outputs.manpage.get()) add(DocumentFormat.MANPAGE)
            }
        },
    )
}
