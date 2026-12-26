// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.batch

import education.cccp.document.AsciidoctorBuildService
import education.cccp.document.AsciidoctorOperations
import education.cccp.document.DocumentConverter
import education.cccp.document.DocumentFormat
import education.cccp.document.DocumentSource
import education.cccp.document.DocumentTheme
import education.cccp.document.a11y.DocumentA11yAttributes
import org.asciidoctor.SafeMode
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.services.ServiceReference
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.File

@DisableCachingByDefault(because = "Idempotence is applicative — source hash is stored in generated file metadata")
public abstract class BatchConvertDocumentsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val sourceDir: DirectoryProperty

    @get:OutputDirectory
    public abstract val outputDir: DirectoryProperty

    @get:Input
    @get:Optional
    public abstract val formats: ListProperty<String>

    @get:Input
    @get:Optional
    public abstract val recursive: Property<Boolean>

    /** Gradle-managed AsciidoctorJ runtime (DOC-PRO-ARCH P1-3). */
    @get:ServiceReference(AsciidoctorBuildService.SERVICE_NAME)
    public abstract val asciidoctorService: Property<AsciidoctorBuildService>

    init {
        group = "document"
        description = "Batch-converts all AsciiDoc files in a directory to the specified formats."
        formats.convention(listOf("html"))
        recursive.convention(true)
    }

    @TaskAction
    public fun batchConvert() {
        val logger = LoggerFactory.getLogger(BatchConvertDocumentsTask::class.java)
        val src = sourceDir.get().asFile
        val out = outputDir.get().asFile
        val fmtList = formats.get()
        val recurse = recursive.get()
        val operations: AsciidoctorOperations = asciidoctorService.orNull ?: DocumentConverter.defaultOperations

        val adocFiles =
            if (recurse) {
                src.walkTopDown().filter { it.isFile && it.extension == "adoc" }.toList()
            } else {
                src.listFiles { f -> f.isFile && f.extension == "adoc" }?.toList() ?: emptyList()
            }

        logger.info("batchConvertDocuments — {} .adoc files found in {}", adocFiles.size, src.absolutePath)

        for (adocFile in adocFiles) {
            val relPath = adocFile.relativeTo(src)
            val targetDir = out.resolve(relPath.parent ?: "")
            targetDir.mkdirs()
            val baseName = adocFile.nameWithoutExtension
            val docSource = DocumentSource(adocFile)
            for (fmt in fmtList) {
                val format = parseFormat(fmt)
                val targetFile = targetDir.resolve("$baseName.${format.extension}")
                convert(adocFile, docSource, format, targetFile, logger, operations)
            }
        }
    }

    private fun parseFormat(raw: String): DocumentFormat =
        when (raw.trim().lowercase()) {
            "html", "html5" -> DocumentFormat.HTML
            "pdf" -> DocumentFormat.PDF
            "epub", "epub3" -> DocumentFormat.EPUB
            "docbook", "docbook5" -> DocumentFormat.DOCBOOK
            "manpage" -> DocumentFormat.MANPAGE
            else -> throw IllegalArgumentException(
                "Unsupported batch format '$raw' (expected html, pdf, epub, docbook or manpage)",
            )
        }

    private fun convert(
        adocFile: File,
        docSource: DocumentSource,
        format: DocumentFormat,
        targetFile: File,
        logger: Logger,
        operations: AsciidoctorOperations,
    ) {
        val binary = format == DocumentFormat.PDF || format == DocumentFormat.EPUB
        if (binary) {
            if (DocumentConverter.shouldSkipBinaryConversion(docSource, targetFile)) {
                logger.info("  {} skip — existing {} for unchanged source: {}", adocFile.name, targetFile.name, targetFile.absolutePath)
                return
            }
            DocumentConverter.convertToFile(
                docSource,
                format.backend,
                targetFile,
                DocumentTheme(),
                SafeMode.SAFE,
                DocumentA11yAttributes.DEFAULT_LANGUAGE,
                operations,
            )
            DocumentConverter.writeBinaryMetadataHeader(docSource, targetFile)
        } else {
            if (DocumentConverter.shouldSkipConversion(docSource, targetFile)) {
                logger.info("  {} skip — existing {} for unchanged source: {}", adocFile.name, targetFile.name, targetFile.absolutePath)
                return
            }
            val content =
                DocumentConverter.convert(
                    docSource,
                    format.backend,
                    DocumentTheme(),
                    SafeMode.SAFE,
                    DocumentA11yAttributes.DEFAULT_LANGUAGE,
                    operations,
                )
            targetFile.writeText(DocumentConverter.buildMetadataHeader(docSource) + content)
        }
        logger.info("  {} -> {}", adocFile.name, targetFile.absolutePath)
    }
}
