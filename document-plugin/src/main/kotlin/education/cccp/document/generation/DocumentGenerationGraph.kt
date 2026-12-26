// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.generation

import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory

/**
 * Orchestrator for AI-assisted AsciiDoc generation (EPIC DOC-2).
 *
 * Resilient pipeline (koog+langchain4j architecture, EPIC L — koog orchestrates,
 * langchain4j executes):
 * ```
 * buildPrompt -> callLlm -> validateAsciiDoc -> finish (or error)
 * ```
 *
 * - **buildPrompt**: assembles the final prompt (system + user).
 * - **callLlm**: invokes the LLM through [DocumentLlmProvider] — langchain4j.
 * - **validateAsciiDoc**: checks that the output is valid AsciiDoc.
 * - **finish** / **error**: terminal states.
 *
 * Ink Economy law: the Gradle task [education.cccp.document.GenerateDocumentTask] checks that
 * a valid artifact exists before invoking this orchestrator.
 *
 * Pattern source: `codebase.koog.VibecodingGraph` (Queens) + KOOG_AGENTIC_PATTERNS.adoc.
 */
public class DocumentGenerationGraph(
    private val llmProvider: DocumentLlmProvider,
) {
    private val log = LoggerFactory.getLogger(DocumentGenerationGraph::class.java)

    /**
     * Main entry point — runs the pipeline and returns the final state.
     * Resilient: any exception becomes an error in the state (no crash).
     */
    public fun execute(initialState: DocumentGenerationState): DocumentGenerationState {
        var state = initialState
        state =
            try {
                buildPromptNode(state)
            } catch (e: Exception) {
                log.warn("[DocumentGenerationGraph] buildPrompt failed: {}", e.message)
                return state.copy(error = "BuildPromptFailed: ${e.message}")
            }
        state =
            try {
                callLlmNode(state)
            } catch (e: Exception) {
                log.warn("[DocumentGenerationGraph] callLlm failed: {}", e.message)
                return state.copy(error = "LlmCallFailed: ${e.message}")
            }
        state =
            try {
                validateAsciiDocNode(state)
            } catch (e: Exception) {
                log.warn("[DocumentGenerationGraph] validateAsciiDoc failed: {}", e.message)
                return state.copy(error = "ValidationFailed: ${e.message}")
            }
        return state
    }

    private fun buildPromptNode(state: DocumentGenerationState): DocumentGenerationState {
        val full =
            buildString {
                if (state.systemPrompt.isNotBlank()) {
                    appendLine(state.systemPrompt)
                    appendLine()
                }
                appendLine("Generate a structured AsciiDoc document answering the following request.")
                appendLine("The document must start with a level-0 title (= Title).")
                appendLine("Use standard AsciiDoc sectioning (==, ===).")
                appendLine()
                appendLine("REQUEST:")
                appendLine(state.prompt)
            }
        log.debug("[DocumentGenerationGraph] built prompt: {} chars", full.length)
        return state.copy(rawOutput = full)
    }

    private fun callLlmNode(state: DocumentGenerationState): DocumentGenerationState {
        val response = runBlocking { llmProvider.call(state.rawOutput) }
        log.info("[DocumentGenerationGraph] LLM response: {} chars", response.length)
        return state.copy(rawOutput = response)
    }

    private fun validateAsciiDocNode(state: DocumentGenerationState): DocumentGenerationState {
        val text = state.rawOutput.trim()
        if (text.isEmpty()) {
            return state.copy(error = "LLM output is empty")
        }
        if (!AsciiDocValidator.isValid(text)) {
            return state.copy(error = "LLM output is not valid AsciiDoc (missing level-0 title '= ...')")
        }
        return state.copy(document = text)
    }
}
