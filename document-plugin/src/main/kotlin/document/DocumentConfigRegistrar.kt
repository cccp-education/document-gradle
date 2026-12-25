// SPDX-License-Identifier: Apache-2.0
package document

import document.batch.BatchConvertDocumentsTask
import document.template.ApplyDocumentTemplateTask
import org.gradle.api.Project
import org.gradle.api.provider.Provider

/** DOC-PRO-ARCH — configuration, templates, notes and batch registrations. */
internal object DocumentConfigRegistrar {
    fun register(
        project: Project,
        ext: DocumentExtension,
        asciidoctorService: Provider<AsciidoctorBuildService>,
    ) {
        registerSerializeDocumentConfig(project, ext)
        registerDeserializeDocumentConfig(project, ext)
        registerReleaseNotesGenerate(project, ext)
        registerApplyDocumentTemplate(project, ext)
        registerBatchConvertDocuments(project, ext, asciidoctorService)
    }

    fun registerSerializeDocumentConfig(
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
            task.enrichPlantUml.set(cliProp(project, "enrichPlantUml").map { it.toBoolean() }.orElse(ext.enrich.plantuml))
            task.enrichImages.set(cliProp(project, "enrichImages").map { it.toBoolean() }.orElse(ext.enrich.images))
            task.enrichPassthrough.set(cliProp(project, "enrichPassthrough").map { it.toBoolean() }.orElse(ext.enrich.passthrough))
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
                    }.orElse(
                        ext.book.pagesDir.asFile
                            .map { it.path },
                    ),
            )
            task.bookPhotosDir.set(
                cliProp(project, "bookPhotosDir")
                    .map {
                        project.layout.projectDirectory
                            .dir(it)
                            .asFile.path
                    }.orElse(
                        ext.book.photosDir.asFile
                            .map { it.path },
                    ),
            )
            task.bookTitle.set(cliProp(project, "bookTitle").orElse(ext.book.title))
            task.bookAuthor.set(cliProp(project, "bookAuthor").orElse(ext.book.author))
            task.bookTocFile.set(
                cliProp(project, "bookTocFile")
                    .map {
                        project.layout.projectDirectory
                            .file(it)
                            .asFile.path
                    }.orElse(
                        ext.book.tocFile.asFile
                            .map { it.path },
                    ),
            )
            task.bookPdfsDir.set(
                cliProp(project, "bookPdfsDir")
                    .map {
                        project.layout.projectDirectory
                            .dir(it)
                            .asFile.path
                    }.orElse(
                        ext.book.pdfsDir.asFile
                            .map { it.path },
                    ),
            )
            task.bookValidationMode.set(cliProp(project, "bookValidationMode").orElse(ext.book.validationMode.map { it.name }))
            task.bookMatterPolicy.set(cliProp(project, "bookMatterPolicy").map { it.uppercase() }.orElse(ext.book.matterPolicy.map { it.name }))
            task.bookMatterBreaks.set(cliProp(project, "bookMatterBreaks").map { it.toBoolean() }.orElse(ext.book.matterBreaks))
            task.bookNavigation.set(cliProp(project, "bookNavigation").map { it.toBoolean() }.orElse(ext.book.navigation))
            task.bookSourceLanguage.set(cliProp(project, "bookSourceLanguage").orElse(ext.book.sourceLanguage))
            task.bookTargetLanguage.set(cliProp(project, "bookTargetLanguage").orElse(ext.book.targetLanguage))
            task.bookTranslateToAll.set(cliProp(project, "bookTranslateToAll").map { it.toBoolean() }.orElse(ext.book.translateToAll))
            task.bookTargetLanguages.set(
                cliProp(project, "bookTargetLanguages")
                    .map { csv -> csv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                    .orElse(ext.book.targetLanguages),
            )
            task.bookPublishFormats.set(
                cliProp(project, "bookPublishFormats")
                    .map { csv -> csv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                    .orElse(ext.book.publishFormats),
            )
            task.bookPublishIncludeSource.set(
                cliProp(project, "bookPublishIncludeSource").map { it.toBoolean() }.orElse(ext.book.includeSource),
            )
        }
    }

    fun registerDeserializeDocumentConfig(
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

    fun registerReleaseNotesGenerate(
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

    fun parseCategoriesCli(raw: String): Map<String, String> =
        raw.split(",").associate { entry ->
            val (type, label) = entry.split("=", limit = 2)
            type.trim() to label.trim()
        }

    fun registerApplyDocumentTemplate(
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

    fun parseTemplateVarsCli(raw: String): Map<String, String> =
        raw.split(",").associate { entry ->
            val (key, value) = entry.split("=", limit = 2)
            key.trim() to value.trim()
        }

    fun registerBatchConvertDocuments(
        project: Project,
        ext: DocumentExtension,
        asciidoctorService: Provider<AsciidoctorBuildService>,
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
            task.asciidoctorService.set(asciidoctorService)
            task.usesService(asciidoctorService)
        }
    }
}
