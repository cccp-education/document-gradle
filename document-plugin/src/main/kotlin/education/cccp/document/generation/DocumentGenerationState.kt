// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.generation

/**
 * Immutable state of the koog AsciiDoc generation graph.
 *
 * DDD ubiquitous language: a [DocumentGenerationState] represents the context
 * of an AI generation request — an input prompt, a produced AsciiDoc document
 * (or a validation error).
 *
 * koog orchestrates the transitions of this state through `copy()` (State Pattern).
 * langchain4j performs the LLM call in the `callLlm` node.
 *
 * @property prompt       The user instruction (description of the document to generate).
 * @property systemPrompt The optional system prompt (workspace AsciiDoc conventions).
 * @property rawOutput    The raw LLM output (before validation).
 * @property document     The valid AsciiDoc document (after validation) — final result.
 * @property error        Error message if generation or validation fails.
 */
public data class DocumentGenerationState(
    val prompt: String,
    val systemPrompt: String = "",
    val rawOutput: String = "",
    val document: String = "",
    val error: String? = null,
) {
    val isFinished: Boolean get() = document.isNotEmpty() || error != null
}
