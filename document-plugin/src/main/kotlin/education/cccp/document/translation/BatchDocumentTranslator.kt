// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import education.cccp.document.translation.validation.PlantUmlValidationReport
import education.cccp.document.translation.validation.PlantUmlValidationResult
import education.cccp.document.translation.validation.TableValidationReport
import org.slf4j.LoggerFactory

public class BatchDocumentTranslator(
    private val documentTranslator: ArticleTranslator,
) {
    private val log = LoggerFactory.getLogger(BatchDocumentTranslator::class.java)

    public fun translateBatch(request: BatchTranslationRequest): BatchTranslationResult {
        val sourceDir = request.sourceDir
        val outputDir = request.outputDir
        val excludes = request.excludeRelativePaths
        val srcLang = request.sourceLanguage
        val tgtLang = request.targetLanguage

        val adocFiles =
            sourceDir
                .walkTopDown()
                .filter { it.isFile && it.extension == "adoc" }
                .filter { file ->
                    val relPath = file.relativeTo(sourceDir).path
                    val dirsToCheck =
                        generateSequence(relPath) { path ->
                            path.lastIndexOf('/').let { if (it > 0) path.substring(0, it) else null }
                        }.toSet()
                    excludes.none { it in dirsToCheck || relPath.startsWith("$it/") }
                }.toList()

        log.info("[translateBatch] {} ({}→{}) — {} files found", sourceDir.name, srcLang, tgtLang, adocFiles.size)

        val translated = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val allTableValidationResults = mutableListOf<education.cccp.document.translation.validation.TableValidationResult.Invalid>()
        val allPlantUmlValidationResults = mutableListOf<PlantUmlValidationResult.Invalid>()

        for ((idx, file) in adocFiles.withIndex()) {
            val relPath = file.relativeTo(sourceDir).path
            val outputFile = outputDir.resolve(relPath)
            log.info("[translateBatch] [{}/{}] {} -> {}", idx + 1, adocFiles.size, relPath, outputFile.path)
            if (request.skipExisting && outputFile.isFile && outputFile.length() > 0) {
                log.info("[translateBatch] [{}/{}] SKIP existing: {}", idx + 1, adocFiles.size, relPath)
                translated.add(relPath)
                continue
            }
            try {
                val original = file.readText()
                // XF-FP3-1 — the diagnostics are *returned*, never read from the
                // translator: the instance is stateless, so nothing leaks from one
                // file to the next and no `clear()` is needed.
                val outcome =
                    when (documentTranslator) {
                        is TracedArticleTranslator -> documentTranslator.translateOutcome(original, srcLang, tgtLang)
                        else -> DocumentTranslation(documentTranslator.translate(original, srcLang, tgtLang))
                    }
                outputFile.parentFile.mkdirs()
                outputFile.writeText(outcome.content)
                translated.add(relPath)
                allTableValidationResults.addAll(outcome.trace.tableValidationResults)
                allPlantUmlValidationResults.addAll(outcome.trace.plantUmlValidationResults)
            } catch (e: Exception) {
                val msg = "$relPath: ${e.message}"
                errors.add(msg)
                log.warn("[translateBatch] ERROR: {}", msg, e)
            }
        }

        if (allTableValidationResults.isNotEmpty()) {
            val report = TableValidationReport.fromResults(allTableValidationResults)
            val reportFile = outputDir.resolve("table-validation-report.json")
            reportFile.parentFile.mkdirs()
            reportFile.writeText(report.toJson())
            log.info("[translateBatch] table validation report written: {}", reportFile.absolutePath)
        }

        if (allPlantUmlValidationResults.isNotEmpty()) {
            val report = PlantUmlValidationReport.fromResults(allPlantUmlValidationResults)
            val reportFile = outputDir.resolve("plantuml-validation-report.json")
            reportFile.parentFile.mkdirs()
            reportFile.writeText(report.toJson())
            log.info("[translateBatch] plantuml validation report written: {}", reportFile.absolutePath)
        }

        log.info("[translateBatch] done — {} translated, {} errors", translated.size, errors.size)
        return BatchTranslationResult(translated, errors)
    }
}
