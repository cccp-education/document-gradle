// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.a11y.DocumentA11yAttributes
import education.cccp.document.security.DocumentIncludeGuard
import education.cccp.document.security.DocumentSecurityPolicy
import education.cccp.document.security.IncludeGuardMode
import education.cccp.document.security.SecurityAdvice
import education.cccp.document.xref.XrefValidationMode
import education.cccp.document.xref.XrefValidationResult
import education.cccp.document.xref.XrefValidator
import org.asciidoctor.SafeMode
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.services.ServiceReference
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import org.slf4j.LoggerFactory

/**
 * AsciiDoc -> format conversion task (AsciidoctorJ).
 *
 * DOC-3: real HTML5 conversion (html5 backend).
 * DOC-4: PDF conversion (pdf backend) — binary, .sourcehash sidecar.
 * DOC-5: EPUB3 (binary, sidecar), DocBook 5 / ManPage (text, metadata header) conversions.
 * DOC-10: theme injection (DocumentTheme) through AsciidoctorJ attributes.
 *
 * Ink Economy law: if the output exists and the source hash matches the hash
 * stored in the generated file metadata, never re-convert.
 */
@DisableCachingByDefault(because = "Idempotence is applicative — source hash is stored in generated file metadata")
public abstract class ConvertDocumentTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val sourceFile: RegularFileProperty

    @get:Input
    public abstract val format: Property<DocumentFormat>

    /**
     * AsciidoctorJ safe-mode guard applied to this conversion (DOC-CR3-2).
     * UNSAFE by default (backward-compatible).
     */
    @get:Input
    public abstract val safeMode: Property<SafeMode>

    /**
     * Include-path guard strictness applied before conversion (DOC-CR4).
     * [IncludeGuardMode.LENIENT] by default (secure default, warn + report).
     */
    @get:Input
    public abstract val includeGuard: Property<IncludeGuardMode>

    /**
     * Cross-reference validation strictness applied before conversion (DOC-XREF-VALIDATE).
     * [XrefValidationMode.OFF] by default (backward-compatible).
     */
    @get:Input
    public abstract val xrefValidation: Property<XrefValidationMode>

    @get:Input
    @get:Optional
    public abstract val outputFileName: Property<String>

    /**
     * DOC-A11Y / GBL-011-3 — document language injected as the `:lang:`
     * AsciidoctorJ attribute (`<html lang>`, EPUB `xml:lang`/`dc:language`).
     */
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
    public abstract val epubStylesheetFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    @get:Optional
    public abstract val logoFile: RegularFileProperty

    /** Gradle-managed AsciidoctorJ runtime (DOC-PRO-ARCH P1-3). */
    @get:ServiceReference(AsciidoctorBuildService.SERVICE_NAME)
    public abstract val asciidoctorService: Property<AsciidoctorBuildService>

    init {
        group = "document"
        metaLanguage.convention(DocumentA11yAttributes.DEFAULT_LANGUAGE)
    }

    @get:Internal
    public val theme: DocumentTheme
        get() =
            DocumentTheme(
                pdfTheme = pdfThemeFile.orNull?.asFile,
                htmlStylesheet = htmlStylesheetFile.orNull?.asFile,
                epubStylesheet = epubStylesheetFile.orNull?.asFile,
                logo = logoFile.orNull?.asFile,
            )

    @TaskAction
    public fun convert() {
        val source = sourceFile.get().asFile
        val fmt = format.get()
        val output = outputFile.get().asFile
        val logger = LoggerFactory.getLogger(ConvertDocumentTask::class.java)
        val docTheme = theme
        val language = metaLanguage.getOrElse(DocumentA11yAttributes.DEFAULT_LANGUAGE)

        if (!source.exists()) {
            logger.warn("{} — source absente : {}", name, source.absolutePath)
            return
        }

        val docSource = DocumentSource(source)

        // DOC-CR4 — pre-flight audit of include:: directives (path traversal / absolute).
        // Runs before any AsciidoctorJ filesystem access, for every backend.
        DocumentIncludeGuard.check(source.readText(), source.parentFile, includeGuard.get(), logger::warn)

        // DOC-XREF-VALIDATE — pre-flight audit of AsciiDoc cross-references (<<id>> / xref:id[]).
        // Runs before any AsciidoctorJ conversion, for every backend. Severity follows the
        // xrefValidation mode (STRICT fails fast, LENIENT warns, OFF stays silent).
        val xrefMode = xrefValidation.get()
        if (xrefMode != XrefValidationMode.OFF) {
            val xrefResult = XrefValidator.validate(source.readText())
            when (xrefMode) {
                XrefValidationMode.STRICT -> {
                    if (xrefResult is XrefValidationResult.Invalid) {
                        throw GradleException(
                            "xref validation failed (STRICT): ${xrefResult.missing.size} unresolved " +
                                "cross-reference(s): ${xrefResult.missing.joinToString()}",
                        )
                    }
                }
                XrefValidationMode.LENIENT -> {
                    if (xrefResult is XrefValidationResult.Invalid) {
                        logger.warn(
                            "xref validation (LENIENT): ${xrefResult.missing.size} unresolved " +
                                "cross-reference(s): ${xrefResult.missing.joinToString()}",
                        )
                    }
                }
                XrefValidationMode.OFF -> Unit
            }
        }

        // DOC-CR5 — defence-in-depth coherence check : an active include guard paired
        // with an UNSAFE AsciidoctorJ SafeMode is an illusion of security (the include
        // audit covers only `include::`, not other filesystem access). Severity follows
        // the includeGuard mode (STRICT fails fast, LENIENT warns, OFF stays silent).
        val advice = DocumentSecurityPolicy.advise(safeMode.get(), includeGuard.get())
        when (advice) {
            is SecurityAdvice.Reject ->
                if (includeGuard.get() == IncludeGuardMode.STRICT) {
                    throw GradleException("Security policy (STRICT) rejected conversion — ${advice.reason}")
                } else {
                    logger.warn("Security policy (LENIENT) — ${advice.reason}")
                }
            is SecurityAdvice.Warn ->
                logger.warn("Security policy (LENIENT) — ${advice.reason}")
            SecurityAdvice.Valid -> Unit
        }

        // The plugin wires the per-build service; a task registered manually
        // (legacy consumer build script) falls back to the standalone runtime.
        val operations: AsciidoctorOperations = asciidoctorService.orNull ?: DocumentConverter.defaultOperations
        val content =
            when (fmt) {
                DocumentFormat.HTML -> DocumentConverter.convertToHtml(docSource, docTheme, safeMode.get(), language, operations)
                DocumentFormat.PDF -> {
                    convertBinary(docSource, output, logger, "pdf", docTheme, safeMode.get(), language, operations)
                    return
                }
                DocumentFormat.EPUB -> {
                    convertBinary(docSource, output, logger, "epub3", docTheme, safeMode.get(), language, operations)
                    return
                }
                DocumentFormat.DOCBOOK -> DocumentConverter.convertToDocBook(docSource, safeMode.get(), language, operations)
                DocumentFormat.MANPAGE -> DocumentConverter.convertToManPage(docSource, safeMode.get(), language, operations)
            }

        if (DocumentConverter.shouldSkipConversion(docSource, output)) {
            logger.info("{} skip — existing output for unchanged source: {}", name, output.absolutePath)
            return
        }

        output.parentFile.mkdirs()
        output.writeText(DocumentConverter.buildMetadataHeader(docSource) + content)
        logger.info("{} — converted -> {} ({} bytes)", name, output.absolutePath, output.length())
    }

    private fun convertBinary(
        docSource: DocumentSource,
        output: java.io.File,
        logger: org.slf4j.Logger,
        backend: String,
        docTheme: DocumentTheme,
        safeMode: SafeMode,
        language: String,
        operations: AsciidoctorOperations,
    ) {
        if (DocumentConverter.shouldSkipBinaryConversion(docSource, output)) {
            logger.info("{} skip — existing {} output for unchanged source: {}", name, backend, output.absolutePath)
            return
        }
        logger.info("{} — {} -> {} ({} backend)", name, docSource.file.name, output.name, backend)
        DocumentConverter.convertToFile(docSource, backend, output, docTheme, safeMode, language, operations)
        DocumentConverter.writeBinaryMetadataHeader(docSource, output)
        logger.info("{} — converted -> {} ({} bytes)", name, output.absolutePath, output.length())
    }
}
