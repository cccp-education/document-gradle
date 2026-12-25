// SPDX-License-Identifier: Apache-2.0
package document

import document.security.IncludeGuardMode
import document.xref.XrefValidationMode
import org.asciidoctor.SafeMode
import org.gradle.api.Project
import org.gradle.api.provider.Provider

/** DOC-PRO-ARCH — content conversion registrations (generate, enrich, convert, handout, collect). */
internal object DocumentContentRegistrar {
    fun register(
        project: Project,
        ext: DocumentExtension,
        asciidoctorService: Provider<AsciidoctorBuildService>,
    ) {
        registerGenerateDocument(project, ext)
        registerEnrichDocument(project, ext)
        registerConvertTasks(project, ext, asciidoctorService)
        registerExportDeckHandout(project, ext, asciidoctorService)
        registerCollectDocumentRetrieve(project, ext)
    }

    fun registerGenerateDocument(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("generateDocument", GenerateDocumentTask::class.java) { task ->
            task.group = "document"
            task.description = "Generates an AsciiDoc document (AI via koog+langchain4j when a prompt is set, otherwise copies the source)."
            val cliSource = cliProp(project, "source").map { project.layout.projectDirectory.file(it) }
            task.sourceFile.set(cliSource.orElse(ext.source))
            task.outputFileName.set(cliProp(project, "outputFileName").orElse("document"))
            task.prompt.set(cliProp(project, "prompt").orElse(ext.prompt))
            task.llmMode.set(cliProp(project, "llmMode").orElse(ext.llmMode))
            task.systemPrompt.set(cliProp(project, "systemPrompt").orElse(ext.systemPrompt))
            task.outputFile.set(project.layout.buildDirectory.file("docs/document/document.adoc"))
        }
    }

    fun registerEnrichDocument(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("enrichDocument", EnrichDocumentTask::class.java) { task ->
            task.description = "Enriches the AsciiDoc document (PlantUML, images, includes, passthrough) — DOC-9."
            val cliSource = cliProp(project, "source").map { project.layout.projectDirectory.file(it) }
            task.sourceFile.set(cliSource.orElse(ext.source))
            task.enrichPlantUml.set(cliProp(project, "enrichPlantUml").map { it.toBoolean() }.orElse(ext.enrich.plantuml))
            task.enrichPassthrough.set(cliProp(project, "enrichPassthrough").map { it.toBoolean() }.orElse(ext.enrich.passthrough))
            task.outputFileName.set(cliProp(project, "outputFileName").orElse("document"))
            task.outputFile.set(
                task.outputFileName.flatMap { name ->
                    project.layout.buildDirectory.file("docs/document/$name-enriched.adoc")
                },
            )
        }
    }

    fun registerConvertTasks(
        project: Project,
        ext: DocumentExtension,
        asciidoctorService: Provider<AsciidoctorBuildService>,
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
                task.description = "Converts the AsciiDoc document to ${format.name} (AsciidoctorJ ${format.backend}). — $epicLabel"
                task.sourceFile.set(cliProp(project, "source").map { project.layout.projectDirectory.file(it) }.orElse(ext.source))
                task.format.set(format)
                task.outputFileName.set(cliProp(project, "outputFileName").orElse("document"))
                task.safeMode.set(cliProp(project, "safeMode").map { SafeMode.valueOf(it.uppercase()) }.orElse(ext.converter.safeMode))
                task.metaLanguage.set(cliProp(project, "metaLanguage").orElse(ext.metadata.language))
                task.includeGuard.set(cliProp(project, "includeGuard").map { IncludeGuardMode.valueOf(it.uppercase()) }.orElse(ext.converter.includeGuard))
                task.xrefValidation.set(
                    cliProp(project, "xrefValidation").map { XrefValidationMode.valueOf(it.uppercase()) }.orElse(ext.converter.xrefValidation),
                )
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
                task.asciidoctorService.set(asciidoctorService)
                task.usesService(asciidoctorService)
            }
        }
    }

    fun registerExportDeckHandout(
        project: Project,
        ext: DocumentExtension,
        asciidoctorService: Provider<AsciidoctorBuildService>,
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
                    .orElse(ext.converter.safeMode),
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
            task.asciidoctorService.set(asciidoctorService)
            task.usesService(asciidoctorService)
        }
    }

    fun registerCollectDocumentRetrieve(
        project: Project,
        ext: DocumentExtension,
    ) {
        project.tasks.register("collectDocumentRetrieve", CollectDocumentRetrieveTask::class.java) { task ->
            task.group = "document"
            task.description =
                "Produces metadata.json + composite-context.json for the N3 runner-gradle integration (assembleCompositeContext). — DOC-6 + DOC-8.3"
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
}
