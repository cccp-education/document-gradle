// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import asciidoc.kernel.AsciiDocReadOptions
import asciidoc.kernel.AsciiDocSource
import education.cccp.document.security.IncludePathValidator
import education.cccp.document.security.IncludeValidationResult
import education.cccp.document.structure.DocumentAsciiDocReaders
import education.cccp.document.structure.DocumentStructureAnalyzer
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.services.ServiceReference
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import org.slf4j.LoggerFactory

/**
 * Reads the AsciiDoc source through the engine-neutral `asciidoc-kernel`
 * reader and writes `structure-diagnostics.json` (GBL-016 US-6).
 *
 * The renderer is unchanged: this task only projects the neutral model and its
 * diagnostics (title, section outline, block counts). `asciidoctorj` is the
 * default engine; `asciidoc-kmp` is opt-in (`reader { engine }` or
 * `-Pdocument.readerEngine`). The task is read-only on the source (Rule 7) and
 * rejects an include escaping the source root before the read.
 */
@DisableCachingByDefault(because = "Neutral-reader diagnostics are opt-in and engine-dependent (AsciidoctorJ JRuby or asciidoc-kmp)")
public abstract class DiagnoseDocumentStructureTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val sourceFile: RegularFileProperty

    @get:Input
    public abstract val readerEngine: Property<String>

    @get:OutputFile
    public abstract val reportFile: RegularFileProperty

    @get:ServiceReference(AsciidoctorBuildService.SERVICE_NAME)
    public abstract val asciidoctorService: Property<AsciidoctorBuildService>

    private val log = LoggerFactory.getLogger(DiagnoseDocumentStructureTask::class.java)

    @TaskAction
    public fun diagnose() {
        val source = sourceFile.get().asFile
        if (!source.exists() || !source.isFile) {
            log.warn("{} — source absente : {}", name, source.absolutePath)
            return
        }
        val text = source.readText()
        val baseDir = source.absoluteFile.parentFile
        val include = IncludePathValidator.validate(text, baseDir)
        if (include is IncludeValidationResult.Invalid) {
            throw GradleException(
                "structure diagnostics refused unsafe include: ${include.reason} " +
                    "'${include.offendingTarget}' at line ${include.line}",
            )
        }

        val engineId = DocumentAsciiDocReaders.canonical(readerEngine.getOrElse(DocumentAsciiDocReaders.DEFAULT_ENGINE_ID))
        val asciidoctor =
            if (engineId == DocumentAsciiDocReaders.DEFAULT_ENGINE_ID) {
                asciidoctorService.orNull?.asciidoctor()
            } else {
                null
            }
        val reader = DocumentAsciiDocReaders.create(engineId, asciidoctor)
        val result =
            reader.read(
                AsciiDocSource(
                    text = text,
                    path = source.absolutePath,
                    baseDir = baseDir,
                ),
                AsciiDocReadOptions(baseDir = baseDir),
            )
        val report = DocumentStructureAnalyzer.analyze(result, engineId)
        reportFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(report.toJson())
        }
        logger.lifecycle(
            "[document] diagnoseDocumentStructure — engine={}, {} section(s), {} diagnostic(s) → {}",
            engineId,
            report.sections.size,
            report.diagnostics.size,
            reportFile.get().asFile.absolutePath,
        )
    }
}
