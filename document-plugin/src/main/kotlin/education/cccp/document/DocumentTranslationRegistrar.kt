// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.translation.RetranslateFrontmatterTask
import education.cccp.document.translation.TranslateDocumentBatchTask
import education.cccp.document.translation.TranslateDocumentTask
import org.gradle.api.Project

/** DOC-PRO-ARCH — translation task registrations. */
internal object DocumentTranslationRegistrar {
    fun register(
        project: Project,
        ext: DocumentExtension,
    ) {
        registerTranslateDocument(project, ext)
        registerTranslateDocumentBatch(project, ext)
        registerRetranslateFrontmatter(project, ext)
    }

    fun registerTranslateDocument(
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

    fun registerTranslateDocumentBatch(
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

    fun registerRetranslateFrontmatter(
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
}
