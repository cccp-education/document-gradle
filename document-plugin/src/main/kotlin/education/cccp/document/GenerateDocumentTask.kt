// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.generation.DocumentGenerationGraph
import education.cccp.document.generation.DocumentGenerationState
import education.cccp.document.generation.DocumentLlmProviderFactory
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
import java.security.MessageDigest

/**
 * `generateDocument` task — AsciiDoc generation (DOC-2).
 *
 * Two modes:
 * 1. **AI mode** (when `prompt` is set): invokes the koog graph [DocumentGenerationGraph]
 *    which orchestrates buildPrompt -> callLlm -> validateAsciiDoc. The LLM (local
 *    Ollama, langchain4j) produces structured AsciiDoc from the prompt. Mode is
 *    configurable through `llmMode` ("ollama" production | "fake" tests).
 * 2. **Copy mode** (otherwise): copies the AsciiDoc source to the output (DOC-1 fallback).
 *
 * Ink Economy law: if the output exists and the prompt/source hash matches the
 * hash stored in the generated file metadata, do not regenerate.
 * AI is a metered service — never re-invoke for an identical result.
 */
@DisableCachingByDefault(because = "Idempotence is applicative — source/prompt hash is stored in generated file metadata")
public abstract class GenerateDocumentTask : DefaultTask() {
    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val sourceFile: RegularFileProperty

    @get:Input
    @get:Optional
    public abstract val outputFileName: Property<String>

    @get:Input
    @get:Optional
    public abstract val prompt: Property<String>

    @get:Input
    public abstract val llmMode: Property<String>

    @get:Input
    @get:Optional
    public abstract val systemPrompt: Property<String>

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    init {
        group = "document"
        description = "Generates an AsciiDoc document (AI via koog+langchain4j when a prompt is set, otherwise copies the source)."
    }

    @TaskAction
    public fun generate() {
        val output = outputFile.get().asFile
        val logger = LoggerFactory.getLogger(GenerateDocumentTask::class.java)
        val mode = llmMode.getOrElse("ollama")
        val promptText = prompt.orNull

        if (promptText != null && promptText.isNotBlank()) {
            generateWithLlm(promptText, mode, output, logger)
        } else {
            copySource(output, logger)
        }
    }

    private fun generateWithLlm(
        promptText: String,
        mode: String,
        output: java.io.File,
        logger: org.slf4j.Logger,
    ) {
        val systemPromptText = systemPrompt.orNull ?: ""
        val inputHash = sha256(promptText + "|" + systemPromptText)

        if (output.exists() && outputHashMatches(output, inputHash)) {
            logger.info("generateDocument skip — existing output for the same prompt (hash {}): {}", inputHash.take(8), output.absolutePath)
            return
        }

        val provider = DocumentLlmProviderFactory.create(mode)
        val graph = DocumentGenerationGraph(provider)
        val initial =
            DocumentGenerationState(
                prompt = promptText,
                systemPrompt = systemPromptText,
            )
        val result = graph.execute(initial)

        if (result.error != null) {
            logger.warn("generateDocument — AI generation error: {}", result.error)
            throw IllegalStateException("Document generation failed: ${result.error}")
        }

        output.parentFile.mkdirs()
        output.writeText(buildMetadataHeader(inputHash) + result.document)
        logger.info("generateDocument — IA ({}) -> {} ({} chars)", mode, output.absolutePath, result.document.length)
    }

    private fun copySource(
        output: java.io.File,
        logger: org.slf4j.Logger,
    ) {
        val source = sourceFile.orNull?.asFile
        if (source == null || !source.exists()) {
            logger.warn("generateDocument — missing source and no prompt defined, nothing to do.")
            return
        }
        if (output.exists() && output.readText() == source.readText()) {
            logger.info("generateDocument skip — identical existing output: {}", output.absolutePath)
            return
        }
        output.parentFile.mkdirs()
        output.writeText(source.readText())
        logger.info("generateDocument — {} -> {}", source.absolutePath, output.absolutePath)
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private fun buildMetadataHeader(hash: String): String = "// document-gradle generated — prompt hash: $hash\n"

    private fun outputHashMatches(
        output: java.io.File,
        expectedHash: String,
    ): Boolean {
        val firstLine = output.bufferedReader().use { it.readLine() } ?: return false
        return firstLine.contains("prompt hash: $expectedHash")
    }
}
