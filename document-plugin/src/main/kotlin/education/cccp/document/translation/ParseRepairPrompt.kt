// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import com.fasterxml.jackson.databind.ObjectMapper

/**
 * US-5 DOC-TRANSLATION-PIPELINE — the strict prompt and response codec of the
 * assisted parsing repair.
 *
 * The assistant (`gemma4:31b-cloud`) never receives or returns AsciiDoc: it
 * receives the failing source + the structured diagnostics and returns a
 * **JSON patch** (line, operation, expected construct, single-line
 * replacement). The orchestrator parses that JSON here, then
 * [ParseRepairValidator] re-parses and re-validates the result.
 *
 * Pure domain: no LLM, no Gradle, no I/O.
 */
public object ParseRepairPrompt {
    private val mapper = ObjectMapper()

    public fun build(
        source: String,
        diagnostics: List<ParseDiagnostic>,
    ): String {
        val findings =
            diagnostics.joinToString("\n") {
                "- line ${it.line} [${it.construct}] expected: ${it.expected} — snippet: ${it.snippet}"
            }
        return """You repair an AsciiDoc *structure*; you never translate, rewrite or summarise.
Return ONLY a JSON object with an "edits" array. Each edit is:
{"line":<1-based int>,"operation":"INSERT|REPLACE|DELETE","expectedConstruct":"<diagnostic construct>","replacement":"<single-line AsciiDoc text>"}
Rules:
- one minimal edit per diagnostic, never a whole-document rewrite;
- "replacement" must not contain a newline;
- INSERT inserts before the given line (line = lines+1 appends);
- REPLACE replaces that line, DELETE removes it;
- return {"edits":[]} if no safe repair exists.

Diagnostics:
$findings

Source:
$source"""
    }

    public fun parse(json: String): ParseRepairResult {
        val root =
            runCatching { mapper.readTree(json) }.getOrElse {
                return ParseRepairResult.Failure("assistant response is not valid JSON")
            }
        val editsNode = root.get("edits") ?: return ParseRepairResult.Failure("missing 'edits' array")
        if (!editsNode.isArray) return ParseRepairResult.Failure("'edits' is not an array")
        if (editsNode.isEmpty) return ParseRepairResult.NoRepair

        val edits = mutableListOf<RepairEdit>()
        for (node in editsNode) {
            val line =
                node.get("line")?.takeIf { it.isInt }?.asInt()
                    ?: return ParseRepairResult.Failure("edit without an integer 'line'")
            val operation =
                node
                    .get("operation")
                    ?.asText()
                    ?.let { raw -> RepairOperation.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
                    ?: return ParseRepairResult.Failure("edit with an unknown 'operation'")
            val expectedConstruct = node.get("expectedConstruct")?.asText().orEmpty()
            val replacement =
                node.get("replacement")?.asText()
                    ?: return ParseRepairResult.Failure("edit without a 'replacement'")
            if (replacement.contains('\n')) {
                return ParseRepairResult.Failure("edit at line $line is not single-line")
            }
            edits += RepairEdit(line, operation, expectedConstruct, replacement)
        }
        return if (edits.isEmpty()) ParseRepairResult.NoRepair else ParseRepairResult.Patch(edits)
    }
}
