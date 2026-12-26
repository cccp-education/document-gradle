// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.a11y.DocumentA11yAttributes
import org.asciidoctor.SafeMode
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.services.ServiceReference
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import org.slf4j.LoggerFactory

/**
 * Converts a slide deck AsciiDoc source into a trainer handout (PDF or HTML)
 * without importing or depending on `slider-gradle` (N2 boundary).
 *
 * The source deck is read-only; speaker notes already present in the deck
 * (`[NOTE.speaker]`) are rendered as part of the handout. Idempotence follows
 * the same source-hash contract as [ConvertDocumentTask].
 */
@DisableCachingByDefault(because = "Idempotence is applicative — source hash is stored in generated metadata")
public abstract class ExportDeckHandoutTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val sourceFile: RegularFileProperty

    @get:Input
    public abstract val format: Property<DocumentFormat>

    @get:Input
    public abstract val safeMode: Property<SafeMode>

    /** DOC-A11Y / GBL-011-3 — document language injected as `:lang:`. */
    @get:Input
    @get:Optional
    public abstract val metaLanguage: Property<String>

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    @get:Optional
    public abstract val pdfThemeFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    @get:Optional
    public abstract val htmlStylesheetFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    @get:Optional
    public abstract val logoFile: RegularFileProperty

    /** Gradle-managed AsciidoctorJ runtime (DOC-PRO-ARCH P1-3). */
    @get:ServiceReference(AsciidoctorBuildService.SERVICE_NAME)
    public abstract val asciidoctorService: Property<AsciidoctorBuildService>

    init {
        group = "document"
        description = "Exports a slide deck AsciiDoc source as a trainer handout (PDF or HTML). — GBL-035 / DOC-SLD-1"
        metaLanguage.convention(DocumentA11yAttributes.DEFAULT_LANGUAGE)
    }

    @TaskAction
    public fun export() {
        val source = sourceFile.get().asFile
        if (!source.exists()) {
            throw GradleException("handout source not found: ${source.absolutePath}")
        }
        val target =
            DeckHandoutPlanner.resolve(
                source = source,
                format = format.get(),
                explicitOutput = outputFile.get().asFile,
                defaultOutputDir = outputFile.get().asFile.parentFile,
            )
        val logger = LoggerFactory.getLogger(ExportDeckHandoutTask::class.java)
        val theme =
            DocumentTheme(
                pdfTheme = pdfThemeFile.orNull?.asFile,
                htmlStylesheet = htmlStylesheetFile.orNull?.asFile,
                logo = logoFile.orNull?.asFile,
            )
        val docSource = DocumentSource(target.source)
        val safe = safeMode.get()
        val language = metaLanguage.getOrElse(DocumentA11yAttributes.DEFAULT_LANGUAGE)
        val operations: AsciidoctorOperations = asciidoctorService.orNull ?: DocumentConverter.defaultOperations
        when (target.format) {
            DocumentFormat.HTML -> exportHtml(docSource, target.output, theme, safe, logger, language, operations)
            DocumentFormat.PDF -> exportPdf(docSource, target.output, theme, safe, logger, language, operations)
            else -> throw GradleException("unsupported handout format ${target.format.name}")
        }
    }

    private fun exportHtml(
        source: DocumentSource,
        output: java.io.File,
        theme: DocumentTheme,
        safeMode: SafeMode,
        logger: org.slf4j.Logger,
        language: String,
        operations: AsciidoctorOperations,
    ) {
        if (DocumentConverter.shouldSkipConversion(source, output)) {
            logger.info("{} skip — existing handout for unchanged source: {}", name, output.absolutePath)
            return
        }
        val content = DocumentConverter.convertToHtml(source, theme, safeMode, language, operations)
        output.parentFile.mkdirs()
        output.writeText(DocumentConverter.buildMetadataHeader(source) + content)
        logger.info("{} — handout HTML -> {}", name, output.absolutePath)
    }

    private fun exportPdf(
        source: DocumentSource,
        output: java.io.File,
        theme: DocumentTheme,
        safeMode: SafeMode,
        logger: org.slf4j.Logger,
        language: String,
        operations: AsciidoctorOperations,
    ) {
        if (DocumentConverter.shouldSkipBinaryConversion(source, output)) {
            logger.info("{} skip — existing handout for unchanged source: {}", name, output.absolutePath)
            return
        }
        DocumentConverter.convertToPdf(source, output, theme, safeMode, language, operations)
        DocumentConverter.writeBinaryMetadataHeader(source, output)
        logger.info("{} — handout PDF -> {}", name, output.absolutePath)
    }
}
