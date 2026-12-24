package document

import document.batch.BatchConvertDocumentsTask
import document.batch.BatchDsl
import document.epub.EpubValidationMode
import document.pdf.PdfValidationMode
import document.security.IncludeGuardMode
import document.semantic.SemanticTableSchema
import document.semantic.TableSemanticsMode
import document.template.ApplyDocumentTemplateTask
import document.template.TemplateDsl
import document.translation.RetranslateFrontmatterTask
import document.translation.TranslateDocumentBatchTask
import document.translation.TranslateDocumentTask
import document.translation.TranslationDsl
import document.translation.validation.PlantUmlValidationConfig
import document.translation.validation.TableValidationConfig
import document.validation.HtmlLinkLintMode
import document.validation.HtmlLinkLintResult
import document.validation.HtmlLinkLinter
import document.xref.XrefValidationMode
import org.asciidoctor.SafeMode
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Plugin Gradle `education.cccp.document` — creation et publication
 * documentaire AsciiDoc multi-format via AsciidoctorJ.
 *
 * DOC-1 (stub) : enregistre l'extension `document { }` et les 8 taches
 * du pipeline. Les conversions (HTML/PDF/EPUB/DocBook/ManPage) sont
 * des stubs no-op ; l'implementation arrive dans DOC-2 -> DOC-5.
 *
 * Ordre de precedent des parametres (pattern planner/codebase) :
 *   CLI (-Pdocument.xxx) > DSL (block document { }) > convention (defaut)
 *
 * Boundary :
 * - Codex (Brooklyn) = READ + RAG — pas de dependance vers codex.
 * - plantuml-gradle (HTOWN) = composition — compileOnly legitime.
 * - planner-gradle (Manhattan) = LLM bridge partage — compileOnly.
 */
class DocumentPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val ext = project.extensions.create("document", DocumentExtension::class.java)

        // Verification DSL - will be initialized in initNested

        // Conventions (defauts)
        ext.outputDir.convention(project.layout.buildDirectory.dir("docs/document"))
        ext.formats.convention(listOf(DocumentFormat.HTML))
        ext.enrichPlantUml.convention(false)
        ext.enrichImages.convention(false)
        ext.enrichPassthrough.convention(false)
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
        )

        // Conventions (defauts)
        ext.outputDir.convention(project.layout.buildDirectory.dir("docs/document"))
        ext.formats.convention(listOf(DocumentFormat.HTML))
        ext.enrichPlantUml.convention(false)
        ext.enrichImages.convention(false)
        ext.enrichPassthrough.convention(false)
        ext.llmMode.convention("ollama")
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
        // DOC-12 extension — book DSL conventions (mirror of legacy flat properties)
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
        ext.bookPublishIncludeSource.convention(false)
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
        // DOC-CR3-2 — converter safeMode default UNSAFE (backward-compatible)
        ext.converter.safeMode.convention(SafeMode.UNSAFE)
        ext.safeMode.convention(SafeMode.UNSAFE)
        // DOC-CR4 — converter includeGuard default OFF (backward-compatible) + mirror flat property
        ext.converter.includeGuard.convention(IncludeGuardMode.OFF)
        ext.includeGuard.convention(ext.converter.includeGuard)
        // DOC-XREF-VALIDATE — converter xrefValidation default OFF (backward-compatible) + mirror flat property
        ext.converter.xrefValidation.convention(XrefValidationMode.OFF)
        ext.xrefValidation.convention(ext.converter.xrefValidation)
        // DOC-HTML-LINT — converter htmlLinkLint default OFF (backward-compatible) + mirror flat property
        ext.converter.htmlLinkLint.convention(HtmlLinkLintMode.OFF)
        ext.htmlLinkLint.convention(ext.converter.htmlLinkLint)
        // DOC-EPUBCHECK — converter epubCheck default OFF (backward-compatible) + mirror flat property
        ext.converter.epubCheck.convention(EpubValidationMode.OFF)
        ext.epubCheck.convention(ext.converter.epubCheck)
        // DOC-PDF-CHECK — converter pdfCheck default OFF (backward-compatible) + mirror flat property
        ext.converter.pdfCheck.convention(PdfValidationMode.OFF)
        ext.pdfCheck.convention(ext.converter.pdfCheck)
        // Verification DSL conventions
        ext.verification.htmlLinks.convention(false)
        // EPIC DOC-SEMANTIC-TABLE — semantic table lifting. OFF by default
        // (backward-compatible: no AST read, no artifact) + mirror flat property.
        ext.semantic.tableSemantics.convention(TableSemanticsMode.OFF)
        ext.tableSemantics.convention(ext.semantic.tableSemantics)
        ext.semantic.schemas.convention(emptyList())

        // DOC-12 — Mirror the legacy flat enrichment properties from the nested block
        // so both `enrich { plantuml.set(true) }` and the flat `enrichPlantUml.set(true)`
        // paths keep working. The flat properties are the source of truth for the
        // existing task wiring.
        ext.enrichPlantUml.convention(ext.enrich.plantuml)
        ext.enrichImages.convention(ext.enrich.images)
        ext.enrichPassthrough.convention(ext.enrich.passthrough)
        // DOC-12 extension — Mirror the legacy flat book properties from the nested block
        // so both `book { title.set("X") }` and the flat `bookTitle.set("X")` paths work.
        ext.bookPagesDir.convention(ext.book.pagesDir)
        ext.bookPhotosDir.convention(ext.book.photosDir)
        ext.bookTitle.convention(ext.book.title)
        ext.bookAuthor.convention(ext.book.author)
        ext.bookTocFile.convention(ext.book.tocFile)
        ext.bookPdfsDir.convention(ext.book.pdfsDir)
        ext.bookValidationMode.convention(ext.book.validationMode)
        ext.bookMatterPolicy.convention(ext.book.matterPolicy)
        ext.bookMatterBreaks.convention(ext.book.matterBreaks)
        ext.bookNavigation.convention(ext.book.navigation)
        ext.bookSourceLanguage.convention(ext.book.sourceLanguage)
        ext.bookTargetLanguage.convention(ext.book.targetLanguage)
        ext.bookTranslateToAll.convention(ext.book.translateToAll)
        ext.bookTargetLanguages.convention(ext.book.targetLanguages)
        ext.bookPublishFormats.convention(ext.book.publishFormats)
        ext.bookPublishIncludeSource.convention(ext.book.includeSource)
        // DOC-CR3-2 — mirror the flat safeMode property from the nested converter block
        ext.safeMode.convention(ext.converter.safeMode)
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

        registerGenerateDocument(project, ext)
        registerEnrichDocument(project, ext)
        registerConvertTasks(project, ext)
        registerExportDeckHandout(project, ext)
        registerCollectDocumentRetrieve(project, ext)
        registerAssembleBook(project, ext)
        registerTranslateBook(project, ext)
        registerTranslateBookAllLanguages(project, ext)
        registerPublishBookAllLanguages(project, ext)
        registerBookPipeline(project, ext)
        registerSerializeDocumentConfig(project, ext)
        registerDeserializeDocumentConfig(project, ext)
        registerReleaseNotesGenerate(project, ext)
        registerApplyDocumentTemplate(project, ext)
        registerBatchConvertDocuments(project, ext)
        registerTranslateDocument(project, ext)
        registerTranslateDocumentBatch(project, ext)
        registerRetranslateFrontmatter(project, ext)
        registerValidateDocumentXref(project, ext)
        registerValidateDocumentEpub(project, ext)
        registerValidateDocumentPdf(project, ext)
        registerValidateDocument(project, ext)
        registerLintHtmlDocument(project, ext)
        registerReportDocumentAccessibility(project, ext)
        registerVerifyHtmlLinksTask(project, ext)
        registerCollectTableSemantics(project, ext)
    }

    private fun cliProp(
        project: Project,
        key: String,
    ) = project.providers.gradleProperty("document.$key")

    private fun cliFile(
        project: Project,
        key: String,
    ) = cliProp(project, key).map { project.layout.projectDirectory.file(it) }

    private fun registerGenerateDocument(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("generateDocument", GenerateDocumentTask::class.java) { task ->
            task.group = "document"
            task.description = "Genere un document AsciiDoc (IA via koog+langchain4j si prompt set, sinon copie source)."
            val cliSource = cliProp(project, "source").map { project.layout.projectDirectory.file(it) }
            task.sourceFile.set(cliSource.orElse(ext.source))
            task.outputFileName.set(cliProp(project, "outputFileName").orElse("document"))
            task.prompt.set(cliProp(project, "prompt").orElse(ext.prompt))
            task.llmMode.set(cliProp(project, "llmMode").orElse(ext.llmMode))
            task.systemPrompt.set(cliProp(project, "systemPrompt").orElse(ext.systemPrompt))
            task.outputFile.set(project.layout.buildDirectory.file("docs/document/document.adoc"))
        }
    }

    private fun registerEnrichDocument(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("enrichDocument", EnrichDocumentTask::class.java) { task ->
            task.description = "Enriches the AsciiDoc document (PlantUML, images, includes, passthrough) — DOC-9."
            val cliSource = cliProp(project, "source").map { project.layout.projectDirectory.file(it) }
            task.sourceFile.set(cliSource.orElse(ext.source))
            task.enrichPlantUml.set(cliProp(project, "enrichPlantUml").map { it.toBoolean() }.orElse(ext.enrichPlantUml))
            task.enrichPassthrough.set(cliProp(project, "enrichPassthrough").map { it.toBoolean() }.orElse(ext.enrichPassthrough))
            task.outputFileName.set(cliProp(project, "outputFileName").orElse("document"))
            task.outputFile.set(
                task.outputFileName.flatMap { name ->
                    project.layout.buildDirectory.file("docs/document/$name-enriched.adoc")
                },
            )
        }
    }

    private fun registerConvertTasks(
        project: Project,
        ext: DocumentExtension,
    ) {
        val conversions =
            listOf(
                "convertDocumentToHtml" to DocumentFormat.HTML,
                "convertDocumentToPdf" to DocumentFormat.PDF,
                "convertDocumentToEpub" to DocumentFormat.EPUB,
                "convertDocumentToDocBook" to DocumentFormat.DOCBOOK,
                "convertDocumentToManPage" to DocumentFormat.MANPAGE,
            )
        conversions.forEach { (name, format) ->
            project.tasks.register(name, ConvertDocumentTask::class.java) { task ->
                val epicLabel =
                    when (format) {
                        DocumentFormat.HTML -> "DOC-3"
                        DocumentFormat.PDF -> "DOC-4"
                        else -> "DOC-5"
                    }
                task.description = "Convertit l'AsciiDoc en ${format.name} (AsciidoctorJ ${format.backend}). — $epicLabel"
                task.sourceFile.set(cliProp(project, "source").map { project.layout.projectDirectory.file(it) }.orElse(ext.source))
                task.format.set(format)
                task.outputFileName.set(cliProp(project, "outputFileName").orElse("document"))
                task.safeMode.set(cliProp(project, "safeMode").map { SafeMode.valueOf(it.uppercase()) }.orElse(ext.safeMode))
                task.metaLanguage.set(cliProp(project, "metaLanguage").orElse(ext.metadata.language))
                task.includeGuard.set(cliProp(project, "includeGuard").map { IncludeGuardMode.valueOf(it.uppercase()) }.orElse(ext.includeGuard))
                task.xrefValidation.set(cliProp(project, "xrefValidation").map { XrefValidationMode.valueOf(it.uppercase()) }.orElse(ext.xrefValidation))
                // S-235 (Option B) — the knob becomes live: the output file derives from
                // `outputFileName` (default "document" → canonical paths, backward compatible).
                // Downstream consumers (validateDocument htmlFilePath, lintHtmlDocument) derive
                // the *same* path from the same knob — never from this task's outputFile (no
                // implicit dependence, S-232 pitfall).
                task.outputFile.set(
                    task.outputFileName.flatMap { name -> project.layout.buildDirectory.file("docs/document/$name.${format.extension}") },
                )
                task.pdfThemeFile.set(cliFile(project, "pdfTheme").orElse(ext.pdfTheme))
                task.htmlStylesheetFile.set(cliFile(project, "htmlStylesheet").orElse(ext.htmlStylesheet))
                task.epubStylesheetFile.set(cliFile(project, "epubStylesheet").orElse(ext.epubStylesheet))
                task.logoFile.set(cliFile(project, "logo").orElse(ext.logo))
            }
        }
    }

    private fun registerExportDeckHandout(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("exportDeckHandout", ExportDeckHandoutTask::class.java) { task ->
            val format =
                cliProp(project, "deckFormat")
                    .map { DeckHandoutPlanner.parseFormat(it) }
                    .orElse(DocumentFormat.PDF)
            task.description =
                "Exports a slide deck AsciiDoc source as a trainer handout (PDF or HTML). " +
                "Properties: -Pdocument.deckSource=<adoc>, -Pdocument.deckFormat=pdf|html, " +
                "-Pdocument.deckOutput=<path> (optional). — GBL-035 / DOC-SLD-1"
            task.sourceFile.set(
                cliProp(project, "deckSource")
                    .map { project.layout.projectDirectory.file(it) }
                    .orElse(ext.source),
            )
            task.format.set(format)
            task.safeMode.set(
                cliProp(project, "safeMode")
                    .map { SafeMode.valueOf(it.uppercase()) }
                    .orElse(ext.safeMode),
            )
            task.metaLanguage.set(cliProp(project, "metaLanguage").orElse(ext.metadata.language))
            val defaultOutputDir = project.layout.buildDirectory.dir("docs/document/handout")
            val computedOutput =
                task.sourceFile.zip(format) { source, fmt ->
                    defaultOutputDir.get().file("${source.asFile.nameWithoutExtension}.${fmt.extension}")
                }
            task.outputFile.set(
                cliProp(project, "deckOutput")
                    .map { project.layout.projectDirectory.file(it) }
                    .orElse(computedOutput),
            )
            task.pdfThemeFile.set(cliFile(project, "pdfTheme").orElse(ext.pdfTheme))
            task.htmlStylesheetFile.set(cliFile(project, "htmlStylesheet").orElse(ext.htmlStylesheet))
            task.logoFile.set(cliFile(project, "logo").orElse(ext.logo))
        }
    }

    private fun registerCollectDocumentRetrieve(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("collectDocumentRetrieve", CollectDocumentRetrieveTask::class.java) { task ->
            task.group = "document"
            task.description =
                "Produit metadata.json + composite-context.json pour l'integration N3 runner-gradle (assembleCompositeContext). — DOC-6 + DOC-8.3"
            task.outputDir.set(project.layout.buildDirectory.dir("docs/document"))
            task.sourceAdoc.set(cliProp(project, "source").orElse(ext.source.map { it.asFile.name }).orElse("source.adoc"))
            task.releaseNotesDirPath.set(
                project.layout.buildDirectory
                    .dir("release-notes")
                    .map { it.asFile.absolutePath },
            )
            // DOC-METADATA-VALIDATION — snapshot the composite validation report if present
            // (emitted by `validateDocument`); absent → validationStatus omitted from metadata.json.
            task.validationReportPath.set(
                project.layout.buildDirectory
                    .file("docs/document/document-validation-report.json")
                    .map { it.asFile.absolutePath },
            )
            // DOC-SEMANTIC-TABLE (D10) — index the semantic-lifting artifact if present
            // (emitted by `collectTableSemantics`); absent → tableSemanticsPath omitted
            // from metadata.json. Same-directory snapshot, zero task dependence.
            task.tableSemanticsPath.set(
                project.layout.buildDirectory
                    .file("docs/document/table-semantics.json")
                    .map { it.asFile.absolutePath },
            )
            // S-236 — the collect follows the same `outputFileName` knob as the conversion
            // (live since S-235), so composite-context.json indexes the real artifacts.
            // Same-knob derivation, zero task dependence (S-232 pitfall respected).
            task.outputFileName.set(cliProp(project, "outputFileName").orElse("document"))
        }
    }

    private fun registerAssembleBook(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("assembleBook", AssembleBookTask::class.java) { task ->
            task.description = "Assembles OCR-ed AsciiDoc pages (codex-gradle output) into a single book. — DOC-11 / DOC-BOOK-VALIDATE-2"
            task.pagesDir.set(cliProp(project, "bookPagesDir").map { project.layout.projectDirectory.dir(it) }.orElse(ext.bookPagesDir))
            task.photosDir.set(cliProp(project, "bookPhotosDir").map { project.layout.projectDirectory.dir(it) }.orElse(ext.bookPhotosDir))
            task.title.set(cliProp(project, "bookTitle").orElse(ext.bookTitle))
            task.author.set(cliProp(project, "bookAuthor").orElse(ext.bookAuthor))
            task.outputFileName.set(cliProp(project, "outputFileName").orElse("book"))
            task.tocFile.set(cliProp(project, "bookTocFile").map { project.layout.projectDirectory.file(it) }.orElse(ext.bookTocFile))
            task.pdfsDir.set(cliProp(project, "bookPdfsDir").map { project.layout.projectDirectory.dir(it) }.orElse(ext.bookPdfsDir))
            task.validationMode.set(
                cliProp(project, "bookValidationMode").map { ValidationMode.valueOf(it) }.orElse(ext.bookValidationMode).orElse(ValidationMode.LENIENT),
            )
            // DOC-BOOK-MATTER — matter policy resolution (default DERIVED) and
            // opt-in matter breaks, driven by the `book { }` DSL or the CLI.
            task.matterPolicyMode.set(
                cliProp(project, "bookMatterPolicy")
                    .map { MatterPolicyMode.valueOf(it.uppercase()) }
                    .orElse(ext.bookMatterPolicy)
                    .orElse(MatterPolicyMode.DERIVED),
            )
            task.matterBreaks.set(
                cliProp(project, "bookMatterBreaks")
                    .map { it.toBoolean() }
                    .orElse(ext.bookMatterBreaks)
                    .orElse(false),
            )
            // DOC-BOOK-CONSISTENCY-B6 — opt-in previous / next navigation links.
            task.navigation.set(
                cliProp(project, "bookNavigation")
                    .map { it.toBoolean() }
                    .orElse(ext.bookNavigation)
                    .orElse(false),
            )
            // S-259 (code-review S-258 B2) — the assembled book follows the same
            // `outputFileName` knob as the rest of the pipeline (S-235/S-236), so the
            // N3 collector (`$outputFileName.adoc`) actually indexes it. Default `book`
            // keeps the canonical `book.adoc` path — backward compatible.
            task.outputFile.set(
                task.outputFileName.flatMap { name ->
                    project.layout.buildDirectory.file("docs/document/$name.adoc")
                },
            )
        }
    }

    private fun registerTranslateBook(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("translateBook", TranslateBookTask::class.java) { task ->
            task.description =
                "Translates the structured scanned book into a target language (domain-level; structure regenerated by BookAssembler). — DOC-BOOK-TRANSLATE"
            task.pagesDir.set(cliProp(project, "bookPagesDir").map { project.layout.projectDirectory.dir(it) }.orElse(ext.bookPagesDir))
            task.photosDir.set(cliProp(project, "bookPhotosDir").map { project.layout.projectDirectory.dir(it) }.orElse(ext.bookPhotosDir))
            task.title.set(cliProp(project, "bookTitle").orElse(ext.bookTitle))
            task.author.set(cliProp(project, "bookAuthor").orElse(ext.bookAuthor))
            task.tocFile.set(cliProp(project, "bookTocFile").map { project.layout.projectDirectory.file(it) }.orElse(ext.bookTocFile))
            task.sourceLanguage.set(cliProp(project, "bookSourceLanguage").orElse(ext.bookSourceLanguage))
            task.targetLanguage.set(cliProp(project, "bookTargetLanguage").orElse(ext.bookTargetLanguage))
            task.llmMode.set(cliProp(project, "translateLlmMode").orElse(ext.translation.llmMode))
            task.skipExisting.set(
                cliProp(project, "bookTranslateSkipExisting").map { it.toBoolean() }.orElse(false),
            )
            // DOC-BOOK-TRANSLATE — output follows the `outputFileName` knob (S-259):
            // `book-<lang>.adoc` by default, so `book.adoc` stays untouched.
            val baseName = cliProp(project, "outputFileName").orElse("book")
            task.outputFile.set(
                baseName.flatMap { name ->
                    task.targetLanguage
                        .map { lang -> "docs/document/$name-$lang.adoc" }
                        .flatMap { project.layout.buildDirectory.file(it) }
                },
            )
            // DOC-BOOK-MATTER + DOC-BOOK-CONSISTENCY-B6 — the translated book
            // mirrors `assembleBook` (same matter policy and navigation knobs).
            task.matterPolicyMode.set(
                cliProp(project, "bookMatterPolicy")
                    .map { MatterPolicyMode.valueOf(it.uppercase()) }
                    .orElse(ext.bookMatterPolicy)
                    .orElse(MatterPolicyMode.DERIVED),
            )
            task.matterBreaks.set(
                cliProp(project, "bookMatterBreaks")
                    .map { it.toBoolean() }
                    .orElse(ext.bookMatterBreaks)
                    .orElse(false),
            )
            task.navigation.set(
                cliProp(project, "bookNavigation")
                    .map { it.toBoolean() }
                    .orElse(ext.bookNavigation)
                    .orElse(false),
            )
        }
    }

    private fun registerTranslateBookAllLanguages(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("translateBookAllLanguages", TranslateBookAllLanguagesTask::class.java) { task ->
            task.description =
                "Translates the structured scanned book into several target languages (domain-level; structure regenerated). — DOC-BOOK-MULTILANG"
            task.pagesDir.set(cliProp(project, "bookPagesDir").map { project.layout.projectDirectory.dir(it) }.orElse(ext.bookPagesDir))
            task.photosDir.set(cliProp(project, "bookPhotosDir").map { project.layout.projectDirectory.dir(it) }.orElse(ext.bookPhotosDir))
            task.title.set(cliProp(project, "bookTitle").orElse(ext.bookTitle))
            task.author.set(cliProp(project, "bookAuthor").orElse(ext.bookAuthor))
            task.tocFile.set(cliProp(project, "bookTocFile").map { project.layout.projectDirectory.file(it) }.orElse(ext.bookTocFile))
            task.sourceLanguage.set(cliProp(project, "bookSourceLanguage").orElse(ext.bookSourceLanguage))
            // DOC-BOOK-MULTILANG — explicit subset (CLI comma-separated) takes precedence
            // over `translateToAll` (decision D4).
            task.targetLanguages.set(
                cliProp(project, "bookTargetLanguages")
                    .map { csv -> csv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                    .orElse(ext.bookTargetLanguages),
            )
            task.translateToAll.set(
                cliProp(project, "bookTranslateToAll")
                    .map { it.toBoolean() }
                    .orElse(ext.bookTranslateToAll)
                    .orElse(false),
            )
            task.llmMode.set(cliProp(project, "translateLlmMode").orElse(ext.translation.llmMode))
            task.skipExisting.set(
                cliProp(project, "bookTranslateSkipExisting").map { it.toBoolean() }.orElse(false),
            )
            // Output follows the `outputFileName` knob: `book-<lang>.adoc` in the
            // docs/document dir (same convention as `translateBook`). The output
            // files are declared dynamically through `@OutputFiles` (one per plan
            // entry), so no overlapping-output claim on the shared directory.
            val baseName = cliProp(project, "outputFileName").orElse("book")
            val outputDir = project.layout.buildDirectory.dir("docs/document")
            task.outputFileName.set(baseName)
            task.outputDir.set(outputDir)
            task.outputFiles.from(
                project.provider {
                    val base = baseName.get()
                    BookLanguagePlanner
                        .plan(
                            sourceLanguage = task.sourceLanguage.getOrElse("fr"),
                            requested = task.targetLanguages.getOrElse(emptyList()),
                            translateToAll = task.translateToAll.getOrElse(false),
                        ).map { target -> project.layout.buildDirectory.file("docs/document/${target.fileName(base)}") }
                },
            )
            task.matterPolicyMode.set(
                cliProp(project, "bookMatterPolicy")
                    .map { MatterPolicyMode.valueOf(it.uppercase()) }
                    .orElse(ext.bookMatterPolicy)
                    .orElse(MatterPolicyMode.DERIVED),
            )
            task.matterBreaks.set(
                cliProp(project, "bookMatterBreaks")
                    .map { it.toBoolean() }
                    .orElse(ext.bookMatterBreaks)
                    .orElse(false),
            )
            task.navigation.set(
                cliProp(project, "bookNavigation")
                    .map { it.toBoolean() }
                    .orElse(ext.bookNavigation)
                    .orElse(false),
            )
        }
    }

    private fun registerPublishBookAllLanguages(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("publishBookAllLanguages", PublishBookAllLanguagesTask::class.java) { task ->
            task.description = "Publishes every translated book (book-<lang>.adoc) into each requested format. — DOC-BOOK-PUBLISH"
            // The sources are the books produced by `translateBookAllLanguages`
            // (same knobs, same plan — never recomputed).
            task.dependsOn("translateBookAllLanguages")
            task.sourceLanguage.set(cliProp(project, "bookSourceLanguage").orElse(ext.bookSourceLanguage))
            task.translateToAll.set(
                cliProp(project, "bookTranslateToAll")
                    .map { it.toBoolean() }
                    .orElse(ext.bookTranslateToAll)
                    .orElse(false),
            )
            task.targetLanguages.set(
                cliProp(project, "bookTargetLanguages")
                    .map { csv -> csv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                    .orElse(ext.bookTargetLanguages),
            )
            // DOC-BOOK-PUBLISH — CLI comma-separated list takes precedence over the DSL.
            task.publishFormats.set(
                cliProp(project, "bookPublishFormats")
                    .map { csv -> csv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                    .orElse(ext.bookPublishFormats),
            )
            // DOC-BOOK-PUBLISH (US-5) — publish the assembled source book too.
            task.includeSource.set(
                cliProp(project, "bookPublishIncludeSource")
                    .map { it.toBoolean() }
                    .orElse(ext.bookPublishIncludeSource)
                    .orElse(false),
            )
            // The assembled source book is produced by `assembleBook`; the
            // dependency is added *only* when includeSource is on, so the default
            // fan-out graph is byte-identical (no surprise upstream task).
            val assembleBook = project.tasks.named("assembleBook")
            task.dependsOn(
                project.provider {
                    if (task.includeSource.getOrElse(false)) listOf(assembleBook) else emptyList<Any>()
                },
            )
            task.skipExisting.set(
                cliProp(project, "bookPublishSkipExisting").map { it.toBoolean() }.orElse(false),
            )
            task.safeMode.set(cliProp(project, "safeMode").map { SafeMode.valueOf(it.uppercase()) }.orElse(ext.safeMode))
            task.pdfThemeFile.set(cliFile(project, "pdfTheme").orElse(ext.pdfTheme))
            task.htmlStylesheetFile.set(cliFile(project, "htmlStylesheet").orElse(ext.htmlStylesheet))
            task.epubStylesheetFile.set(cliFile(project, "epubStylesheet").orElse(ext.epubStylesheet))
            task.logoFile.set(cliFile(project, "logo").orElse(ext.logo))
            val baseName = cliProp(project, "outputFileName").orElse("book")
            val outputDir = project.layout.buildDirectory.dir("docs/document")
            task.outputFileName.set(baseName)
            task.outputDir.set(outputDir)
            // @OutputFiles (piège #40): the docs/document/ directory is shared by
            // several tasks — an @OutputDirectory would claim it and create an
            // output conflict. The collection mirrors the resolved plan exactly.
            task.outputFiles.from(
                project.provider {
                    val base = baseName.get()
                    val languages =
                        BookLanguagePlanner.plan(
                            sourceLanguage = task.sourceLanguage.getOrElse("fr"),
                            requested = task.targetLanguages.getOrElse(emptyList()),
                            translateToAll = task.translateToAll.getOrElse(false),
                        )
                    BookPublicationPlanner
                        .plan(
                            languages,
                            base,
                            task.publishFormats.getOrElse(emptyList()),
                            sourceLanguage = task.sourceLanguage.getOrElse("fr"),
                            includeSource = task.includeSource.getOrElse(false),
                        ).map { target -> project.layout.buildDirectory.file("docs/document/${target.outputFileName}") }
                },
            )
        }
    }

    private fun registerBookPipeline(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("bookPipeline") { task ->
            task.group = "document"
            task.description = "Composite book pipeline: assemble -> enrich -> HTML/PDF/EPUB -> collect. — DOC-11"
        }
        project.tasks.named("bookPipeline").configure { task ->
            task.dependsOn(
                "assembleBook",
                "translateBook",
                "enrichDocument",
                "convertDocumentToHtml",
                "lintHtmlDocument",
                "convertDocumentToPdf",
                "convertDocumentToEpub",
                "collectDocumentRetrieve",
            )
        }
        val assembleBook = project.tasks.named("assembleBook", AssembleBookTask::class.java)
        val translateBook = project.tasks.named("translateBook", TranslateBookTask::class.java)
        val enrichDocument = project.tasks.named("enrichDocument")
        val html = project.tasks.named("convertDocumentToHtml", ConvertDocumentTask::class.java)
        val pdf = project.tasks.named("convertDocumentToPdf", ConvertDocumentTask::class.java)
        val epub = project.tasks.named("convertDocumentToEpub", ConvertDocumentTask::class.java)
        val collect = project.tasks.named("collectDocumentRetrieve")
        translateBook.configure { it.mustRunAfter(assembleBook) }
        enrichDocument.configure { it.mustRunAfter(assembleBook) }
        // DOC-BOOK-TRANSLATE (US-3) — the converters may consume the translated
        // book; ordering is fixed at configuration time (a `whenReady` ordering
        // would be too late, the graph order already computed). `translateBook`
        // is always in the bookPipeline graph and is a no-op without a target
        // language, so this is harmless for the untranslated pipeline.
        html.configure { it.mustRunAfter(translateBook) }
        pdf.configure { it.mustRunAfter(translateBook) }
        epub.configure { it.mustRunAfter(translateBook) }
        html.configure { it.mustRunAfter(enrichDocument) }
        pdf.configure { it.mustRunAfter(enrichDocument) }
        epub.configure { it.mustRunAfter(enrichDocument) }
        // DOC-BOOK-DOMAIN-3 — the converters must consume the *assembled* book
        // (output of assembleBook), not ext.source which is unrelated to the
        // book pipeline. This is what makes `bookPipeline` actually produce a
        // navigable HTML/PDF/EPUB of the assembled book (BOOK-4).
        // DOC-BOOK-TRANSLATE (US-3) — when a target language is configured, the
        // converters consume the *translated* book (output of translateBook)
        // instead, so the whole pipeline publishes the translated book.
        // The override is applied ONLY when `bookPipeline` is in the task graph,
        // so the standalone `convertDocumentToHtml` (driven by `ext.source`) keeps
        // working — otherwise its sourceFile is permanently hijacked to a
        // non-existent book.adoc (latent bug).
        project.gradle.taskGraph.whenReady { graph ->
            if (graph.hasTask(project.tasks.named("bookPipeline").get())) {
                val target =
                    cliProp(project, "bookTargetLanguage")
                        .orElse(ext.bookTargetLanguage)
                        .getOrElse("")
                val translated = target.isNotBlank()
                if (translated) {
                    html.get().sourceFile.set(translateBook.flatMap { t -> t.outputFile })
                    pdf.get().sourceFile.set(translateBook.flatMap { t -> t.outputFile })
                    epub.get().sourceFile.set(translateBook.flatMap { t -> t.outputFile })
                } else {
                    html.get().sourceFile.set(assembleBook.flatMap { t -> t.outputFile })
                    pdf.get().sourceFile.set(assembleBook.flatMap { t -> t.outputFile })
                    epub.get().sourceFile.set(assembleBook.flatMap { t -> t.outputFile })
                }
            }
        }
        collect.configure { it.mustRunAfter(listOf(html, pdf, epub)) }
    }

    private fun registerSerializeDocumentConfig(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("serializeDocumentConfig", SerializeDocumentConfigTask::class.java) { task ->
            task.group = "document"
            task.description = "Serialises the unified document { } DSL configuration to document-config.json (N3 contract). — DOC-12"
            val cliSource = cliProp(project, "source").map { project.layout.projectDirectory.file(it) }
            task.sourceFile.set(cliSource.orElse(ext.source))
            task.outputDir.set(project.layout.buildDirectory.dir("docs/document"))
            // Flat enrichment flags (legacy + nested mirror)
            task.enrichPlantUml.set(cliProp(project, "enrichPlantUml").map { it.toBoolean() }.orElse(ext.enrichPlantUml))
            task.enrichImages.set(cliProp(project, "enrichImages").map { it.toBoolean() }.orElse(ext.enrichImages))
            task.enrichPassthrough.set(cliProp(project, "enrichPassthrough").map { it.toBoolean() }.orElse(ext.enrichPassthrough))
            // Outputs flags
            task.outputHtml.set(cliProp(project, "outputHtml").map { it.toBoolean() }.orElse(ext.outputs.html))
            task.outputPdf.set(cliProp(project, "outputPdf").map { it.toBoolean() }.orElse(ext.outputs.pdf))
            task.outputEpub.set(cliProp(project, "outputEpub").map { it.toBoolean() }.orElse(ext.outputs.epub))
            task.outputDocbook.set(cliProp(project, "outputDocbook").map { it.toBoolean() }.orElse(ext.outputs.docbook))
            task.outputManpage.set(cliProp(project, "outputManpage").map { it.toBoolean() }.orElse(ext.outputs.manpage))
            // Theme files
            task.pdfThemeFile.set(cliFile(project, "pdfTheme").orElse(ext.pdfTheme))
            task.htmlStylesheetFile.set(cliFile(project, "htmlStylesheet").orElse(ext.htmlStylesheet))
            task.epubStylesheetFile.set(cliFile(project, "epubStylesheet").orElse(ext.epubStylesheet))
            task.logoFile.set(cliFile(project, "logo").orElse(ext.logo))
            // Metadata
            task.metaTitle.set(cliProp(project, "metaTitle").orElse(ext.metadata.title))
            task.metaAuthor.set(cliProp(project, "metaAuthor").orElse(ext.metadata.author))
            task.metaLanguage.set(cliProp(project, "metaLanguage").orElse(ext.metadata.language))
            // Book (DOC-12 extension — book { } serialisation)
            task.bookPagesDir.set(
                cliProp(project, "bookPagesDir")
                    .map {
                        project.layout.projectDirectory
                            .dir(it)
                            .asFile.path
                    }.orElse(ext.bookPagesDir.asFile.map { it.path }),
            )
            task.bookPhotosDir.set(
                cliProp(project, "bookPhotosDir")
                    .map {
                        project.layout.projectDirectory
                            .dir(it)
                            .asFile.path
                    }.orElse(ext.bookPhotosDir.asFile.map { it.path }),
            )
            task.bookTitle.set(cliProp(project, "bookTitle").orElse(ext.bookTitle))
            task.bookAuthor.set(cliProp(project, "bookAuthor").orElse(ext.bookAuthor))
            task.bookTocFile.set(
                cliProp(project, "bookTocFile")
                    .map {
                        project.layout.projectDirectory
                            .file(it)
                            .asFile.path
                    }.orElse(ext.bookTocFile.asFile.map { it.path }),
            )
            task.bookPdfsDir.set(
                cliProp(project, "bookPdfsDir")
                    .map {
                        project.layout.projectDirectory
                            .dir(it)
                            .asFile.path
                    }.orElse(ext.bookPdfsDir.asFile.map { it.path }),
            )
            task.bookValidationMode.set(cliProp(project, "bookValidationMode").orElse(ext.bookValidationMode.map { it.name }))
            task.bookMatterPolicy.set(cliProp(project, "bookMatterPolicy").map { it.uppercase() }.orElse(ext.bookMatterPolicy.map { it.name }))
            task.bookMatterBreaks.set(cliProp(project, "bookMatterBreaks").map { it.toBoolean() }.orElse(ext.bookMatterBreaks))
            task.bookNavigation.set(cliProp(project, "bookNavigation").map { it.toBoolean() }.orElse(ext.bookNavigation))
            task.bookSourceLanguage.set(cliProp(project, "bookSourceLanguage").orElse(ext.bookSourceLanguage))
            task.bookTargetLanguage.set(cliProp(project, "bookTargetLanguage").orElse(ext.bookTargetLanguage))
            task.bookTranslateToAll.set(cliProp(project, "bookTranslateToAll").map { it.toBoolean() }.orElse(ext.bookTranslateToAll))
            task.bookTargetLanguages.set(
                cliProp(project, "bookTargetLanguages")
                    .map { csv -> csv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                    .orElse(ext.bookTargetLanguages),
            )
            task.bookPublishFormats.set(
                cliProp(project, "bookPublishFormats")
                    .map { csv -> csv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                    .orElse(ext.bookPublishFormats),
            )
            task.bookPublishIncludeSource.set(
                cliProp(project, "bookPublishIncludeSource").map { it.toBoolean() }.orElse(ext.bookPublishIncludeSource),
            )
        }
    }

    private fun registerDeserializeDocumentConfig(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("deserializeDocumentConfig", DeserializeDocumentConfigTask::class.java) { task ->
            task.group = "document"
            task.description = "Deserialises document-config.json back to DocumentPipelineConfig and re-serialises it (DOC-12 round-trip validation)."
            val defaultInput = project.layout.buildDirectory.file("docs/document/document-config.json")
            task.inputFile.set(defaultInput)
            project.providers.gradleProperty("document.deserializeInput").orNull?.let { cliPath ->
                task.inputFile.set(project.layout.projectDirectory.file(cliPath))
            }
            task.outputDir.set(project.layout.buildDirectory.dir("docs/document-roundtrip"))
        }
    }

    private fun registerReleaseNotesGenerate(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("releaseNotesGenerate", ReleaseNotesGenerateTask::class.java) { task ->
            task.group = "document"
            task.description = "Generates release notes AsciiDoc/Markdown/JSON from git log between two tags (DOC-8)."
            task.fromTag.set(cliProp(project, "releaseNotesFromTag").orElse(ext.releaseNotes.fromTag))
            task.toTag.set(cliProp(project, "releaseNotesToTag").orElse(ext.releaseNotes.toTag))
            task.version.set(cliProp(project, "releaseNotesVersion").orElse(ext.releaseNotes.version))
            task.includeDownloads.set(
                cliProp(project, "releaseNotesIncludeDownloads")
                    .map { it.toBoolean() }
                    .orElse(ext.releaseNotes.includeDownloads),
            )
            task.rendererType.set(cliProp(project, "releaseNotesRendererType").orElse(ext.releaseNotes.rendererType))
            task.llmMode.set(cliProp(project, "releaseNotesLlmMode").orElse(ext.releaseNotes.llmMode))
            task.categories.set(
                cliProp(project, "releaseNotesCategories")
                    .map { parseCategoriesCli(it) }
                    .orElse(ext.releaseNotes.categories),
            )
            task.outputDir.set(project.layout.buildDirectory.dir("release-notes"))
        }
    }

    private fun parseCategoriesCli(raw: String): Map<String, String> =
        raw.split(",").associate { entry ->
            val (type, label) = entry.split("=", limit = 2)
            type.trim() to label.trim()
        }

    private fun registerApplyDocumentTemplate(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("applyDocumentTemplate", ApplyDocumentTemplateTask::class.java) { task ->
            task.group = "document"
            task.description = "Applies variable substitution to an AsciiDoc template ({{variable}} syntax). — DOC-13"
            val cliTemplate = cliProp(project, "templateFile").map { project.layout.projectDirectory.file(it) }
            task.templateFile.set(cliTemplate.orElse(project.layout.projectDirectory.file(ext.template.templateFile)))
            task.variables.set(
                cliProp(project, "templateVars")
                    .map { parseTemplateVarsCli(it) }
                    .orElse(ext.template.variables),
            )
            task.failOnMissingVariable.set(
                cliProp(project, "templateFailOnMissing")
                    .map { it.toBoolean() }
                    .orElse(ext.template.failOnMissingVariable),
            )
            task.outputFile.set(
                project.layout.buildDirectory.file(
                    project.providers
                        .gradleProperty("document.templateOutputFileName")
                        .orElse(ext.template.outputFileName)
                        .map { "docs/document/$it.adoc" },
                ),
            )
        }
    }

    private fun parseTemplateVarsCli(raw: String): Map<String, String> =
        raw.split(",").associate { entry ->
            val (key, value) = entry.split("=", limit = 2)
            key.trim() to value.trim()
        }

    private fun registerBatchConvertDocuments(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("batchConvertDocuments", BatchConvertDocumentsTask::class.java) { task ->
            task.group = "document"
            task.description = "Batch-converts all AsciiDoc files in a directory to the specified formats. — DOC-14"
            task.sourceDir.set(
                cliProp(project, "batchSourceDir")
                    .map { project.layout.projectDirectory.dir(it) }
                    .orElse(ext.batch.sourceDir.map { project.layout.projectDirectory.dir(it) }),
            )
            task.outputDir.convention(project.layout.buildDirectory.dir("docs/batch"))
            task.formats.set(
                cliProp(project, "batchFormats")
                    .map { it.split(",").map { f -> f.trim() } }
                    .orElse(ext.batch.formats),
            )
            task.recursive.set(
                cliProp(project, "batchRecursive")
                    .map { it.toBoolean() }
                    .orElse(ext.batch.recursive),
            )
        }
    }

    private fun registerTranslateDocument(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("translateDocument", TranslateDocumentTask::class.java) { task ->
            task.group = "document"
            task.description = "Translates an AsciiDoc document from source language to target language via LLM. — DOC-TRANSLATE"
            val cliSource = cliProp(project, "translateSource").map { project.layout.projectDirectory.file(it) }
            task.sourceFile.set(cliSource.orElse(ext.translation.sourceFile.map { project.layout.projectDirectory.file(it) }))
            task.sourceLanguage.set(cliProp(project, "translateSourceLang").orElse(ext.translation.sourceLanguage))
            task.targetLanguage.set(cliProp(project, "translateTargetLang").orElse(ext.translation.targetLanguage))
            task.llmMode.set(cliProp(project, "translateLlmMode").orElse(ext.translation.llmMode))
            task.tableValidationMode.set(cliProp(project, "translateTableValidation").orElse(ext.translation.tableValidation.mode))
            task.plantUmlValidationMode.set(cliProp(project, "translatePlantUmlValidation").orElse(ext.translation.plantUmlValidation.mode))
            task.outputFile.set(
                project.layout.buildDirectory.file(
                    project.providers
                        .gradleProperty("document.translateOutputFileName")
                        .orElse(ext.translation.outputFileName)
                        .map { "docs/document/$it-${ext.translation.targetLanguage.get()}.adoc" },
                ),
            )
        }
    }

    private fun registerTranslateDocumentBatch(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("translateDocumentBatch", TranslateDocumentBatchTask::class.java) { task ->
            task.group = "document"
            task.description = "Batch-translates all AsciiDoc files in a directory from source language to target language via LLM. — DOC-TRANSLATE-BATCH"
            val cliSourceDir = cliProp(project, "translateBatchSourceDir").map { project.layout.projectDirectory.dir(it) }
            task.sourceDir.set(cliSourceDir.orElse(ext.translation.batchSourceDir.map { project.layout.projectDirectory.dir(it) }))
            task.outputDir.set(
                project.layout.buildDirectory.dir(
                    project.providers
                        .gradleProperty("document.translateBatchOutputDir")
                        .orElse(ext.translation.batchOutputDir)
                        .map { if (it.isBlank()) "docs/translation" else it },
                ),
            )
            task.sourceLanguage.set(cliProp(project, "translateSourceLang").orElse(ext.translation.sourceLanguage))
            task.targetLanguage.set(cliProp(project, "translateTargetLang").orElse(ext.translation.targetLanguage))
            task.llmMode.set(cliProp(project, "translateLlmMode").orElse(ext.translation.llmMode))
            task.tableValidationMode.set(cliProp(project, "translateTableValidation").orElse(ext.translation.tableValidation.mode))
            task.plantUmlValidationMode.set(cliProp(project, "translatePlantUmlValidation").orElse(ext.translation.plantUmlValidation.mode))
            task.excludePaths.set(cliProp(project, "translateBatchExcludePaths").orElse(ext.translation.batchExcludePaths))
            task.treeMode.set(
                cliProp(project, "translateBatchTree")
                    .orElse(project.providers.gradleProperty("document.translateBatchTree"))
                    .map { it.toBoolean() }
                    .orElse(false),
            )
        }
    }

    private fun registerRetranslateFrontmatter(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("retranslateFrontmatter", RetranslateFrontmatterTask::class.java) { task ->
            task.group = "document"
            task.description =
                "Re-translates stale frontmatter (title/summary/description) in target AsciiDoc files, preserving already-translated body blocks. — DOC-FRONTMATTER-RETRANSLATE"
            val cliSourceDir = cliProp(project, "retranslateSourceDir").map { project.layout.projectDirectory.dir(it) }
            task.sourceDir.set(cliSourceDir.orElse(ext.translation.batchSourceDir.map { project.layout.projectDirectory.dir(it) }))
            val tgtLang = cliProp(project, "translateTargetLang").orElse(ext.translation.targetLanguage)
            task.targetDirPath.set(
                tgtLang.flatMap { lang ->
                    cliProp(project, "retranslateTargetDir")
                        .orElse(project.providers.gradleProperty("document.retranslateTargetDir"))
                        .orElse(ext.translation.batchOutputDir)
                        .map { outputDir -> "$outputDir/$lang" }
                },
            )
            task.sourceLanguage.set(cliProp(project, "translateSourceLang").orElse(ext.translation.sourceLanguage))
            task.targetLanguage.set(tgtLang)
            task.llmMode.set(cliProp(project, "translateLlmMode").orElse(ext.translation.llmMode))
        }
    }

    private fun registerValidateDocumentPdf(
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
            task.pdfCheck.set(cliProp(project, "pdfCheck").map { PdfValidationMode.valueOf(it.uppercase()) }.orElse(ext.pdfCheck))
            // Pitfall S-233 #2 — mustRunAfter orders but never couples: the audit runs
            // after the PDF conversion when both are requested, but stays usable
            // standalone (no implicit dependence on the producer's outputFile).
            task.mustRunAfter("convertDocumentToPdf")
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/pdf-validation-report.json"))
        }
    }

    private fun registerValidateDocumentEpub(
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
            task.epubCheck.set(cliProp(project, "epubCheck").map { EpubValidationMode.valueOf(it.uppercase()) }.orElse(ext.epubCheck))
            // Pitfall S-233 #2 — mustRunAfter orders but never couples: the audit runs
            // after the EPUB conversion when both are requested, but stays usable
            // standalone (no implicit dependence on the producer's outputFile).
            task.mustRunAfter("convertDocumentToEpub")
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/epub-validation-report.json"))
        }
    }

    private fun registerValidateDocumentXref(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("validateDocumentXref", ValidateDocumentXrefTask::class.java) { task ->
            task.group = "document"
            task.description = "Validates AsciiDoc cross-references (<<id>> / xref:id[]) in the source and writes a JSON report. — DOC-XREF-VALIDATE"
            task.sourceFile.set(cliProp(project, "source").map { project.layout.projectDirectory.file(it) }.orElse(ext.source))
            task.xrefValidation.set(cliProp(project, "xrefValidation").map { XrefValidationMode.valueOf(it.uppercase()) }.orElse(ext.xrefValidation))
            task.reportFile.set(project.layout.buildDirectory.file("docs/document/xref-validation-report.json"))
        }
    }

    private fun registerValidateDocument(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("validateDocument", ValidateDocumentTask::class.java) { task ->
            task.group = "document"
            task.description =
                "Composite pre-flight validation (include guard + xref + security policy + HTML link lint) of the AsciiDoc source, writes a consolidated JSON report. — DOC-VALIDATE-COMPOSITE + DOC-VALIDATE-HTML-LINT"
            task.sourceFile.set(cliProp(project, "source").map { project.layout.projectDirectory.file(it) }.orElse(ext.source))
            task.includeGuard.set(cliProp(project, "includeGuard").map { IncludeGuardMode.valueOf(it.uppercase()) }.orElse(ext.includeGuard))
            task.xrefValidation.set(cliProp(project, "xrefValidation").map { XrefValidationMode.valueOf(it.uppercase()) }.orElse(ext.xrefValidation))
            task.safeMode.set(cliProp(project, "safeMode").map { SafeMode.valueOf(it.uppercase()) }.orElse(ext.safeMode))
            // Fourth guard (DOC-VALIDATE-HTML-LINT) — same knob as `lintHtmlDocument` :
            // converter { htmlLinkLint } + flat mirror + CLI `-Pdocument.htmlLinkLint`.
            task.htmlLinkLint.set(cliProp(project, "htmlLinkLint").map { HtmlLinkLintMode.valueOf(it.uppercase()) }.orElse(ext.htmlLinkLint))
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

    private fun registerLintHtmlDocument(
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
    private fun registerReportDocumentAccessibility(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("reportDocumentAccessibility", ReportDocumentAccessibilityTask::class.java) { task ->
            task.group = "document"
            task.description =
                "Écrit le rapport d'accessibilité (a11y-report.json) consommé par academy — DOC-A11Y / GBL-011-3"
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

    private fun registerVerifyHtmlLinksTask(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("verifyHtmlLinks") { task ->
            task.group = "verification"
            task.description = "Vérifie les liens internes du document HTML produit (optionnel, activé par verification { htmlLinks.set(true) })."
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

    private fun registerCollectTableSemantics(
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
                    .orElse(ext.tableSemantics),
            )
            // Schemas are a structured consumer declaration — DSL only (a CSV CLI
            // cannot express index/header/required columns). Mode stays CLI-overridable.
            task.schemas.set(ext.semantic.schemas)
            task.safeMode.set(cliProp(project, "safeMode").map { SafeMode.valueOf(it.uppercase()) }.orElse(ext.safeMode))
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
}
