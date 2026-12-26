// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import contracts.i18n.TranslationService
import education.cccp.document.translation.validation.ValidationMode
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import org.slf4j.LoggerFactory

@DisableCachingByDefault(because = "Translation output depends on LLM which is non-deterministic")
public abstract class TranslateDocumentTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val sourceFile: RegularFileProperty

    @get:Input
    @get:Optional
    public abstract val sourceLanguage: Property<String>

    @get:Input
    @get:Optional
    public abstract val targetLanguage: Property<String>

    @get:Input
    @get:Optional
    public abstract val llmMode: Property<String>

    @get:Input
    @get:Optional
    public abstract val tableValidationMode: Property<String>

    @get:Input
    @get:Optional
    public abstract val plantUmlValidationMode: Property<String>

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    init {
        group = "document"
        description = "Translates an AsciiDoc document from source language to target language via LLM."
        sourceLanguage.convention("fr")
        targetLanguage.convention("en")
        llmMode.convention("ollama")
        tableValidationMode.convention("LENIENT")
        plantUmlValidationMode.convention("LENIENT")
    }

    @TaskAction
    public fun translate() {
        val logger = LoggerFactory.getLogger(TranslateDocumentTask::class.java)
        val source = sourceFile.get().asFile
        val output = outputFile.get().asFile
        val srcLang = sourceLanguage.get()
        val tgtLang = targetLanguage.get()
        val mode = llmMode.get()
        val validationMode =
            try {
                ValidationMode.valueOf(tableValidationMode.get().uppercase())
            } catch (_: IllegalArgumentException) {
                ValidationMode.LENIENT
            }
        val plantUmlValidationMode =
            try {
                ValidationMode.valueOf(plantUmlValidationMode.get().uppercase())
            } catch (_: IllegalArgumentException) {
                ValidationMode.LENIENT
            }

        val translationService: TranslationService =
            when (mode.lowercase()) {
                "fake" -> FakeTranslationService(" [${tgtLang.uppercase()}]")
                "ollama" -> PooledOllamaTranslationAdapter.create()
                else -> throw IllegalArgumentException("Unknown llmMode: '$mode' — expected 'ollama' or 'fake'")
            }

        val translator = DocumentTranslator(translationService, tableValidationMode = validationMode, plantUmlValidationMode = plantUmlValidationMode)
        val original = source.readText()
        val rendered = translator.translate(original, srcLang, tgtLang)

        output.parentFile.mkdirs()
        output.writeText(rendered)
        logger.info("translateDocument — {} ({}→{}) -> {}", source.name, srcLang, tgtLang, output.absolutePath)
    }
}
