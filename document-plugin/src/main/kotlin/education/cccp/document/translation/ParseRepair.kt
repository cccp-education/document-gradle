// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import java.security.MessageDigest

/**
 * US-5 DOC-TRANSLATION-PIPELINE — assisted parsing repair (phase 1).
 *
 * The deterministic parser runs first ([AsciiDocParser.parseStrict]); only a
 * [ParseSeverity.ERROR] diagnostic triggers the repair assistant (the pilot
 * chose `gemma4:31b-cloud`). The LLM **proposes** a minimal patch; the code
 * applies it, re-parses in strict mode and re-validates the renderer/parser
 * round-trip. An unvalidated patch is never accepted (fallback `Failed`).
 *
 * This file is pure domain: no LLM, no Gradle, no I/O. The LLM adapter lives in
 * the orchestrator and only implements [ParseRepairPort].
 */
public enum class RepairOperation { INSERT, REPLACE, DELETE }

public data class RepairEdit(
    /** 1-based line in the source document. */
    val line: Int,
    val operation: RepairOperation,
    val expectedConstruct: String,
    val replacement: String,
)

public sealed interface ParseRepairResult {
    public data class Patch(
        val edits: List<RepairEdit>,
    ) : ParseRepairResult

    public data object NoRepair : ParseRepairResult

    public data class Failure(
        val reason: String,
    ) : ParseRepairResult
}

/** The LLM seam: it proposes a patch for a set of diagnostics, never the tree. */
public fun interface ParseRepairPort {
    public fun propose(
        source: String,
        diagnostics: List<ParseDiagnostic>,
    ): ParseRepairResult
}

public sealed interface ParseRepairOutcome {
    public data class Parsed(
        val article: PivotArticle,
        val diagnostics: List<ParseDiagnostic>,
        val repaired: Boolean,
    ) : ParseRepairOutcome

    public data class Failed(
        val diagnostics: List<ParseDiagnostic>,
        val reason: String,
    ) : ParseRepairOutcome
}

public sealed interface RepairValidation {
    public data class Valid(
        val repairedSource: String,
        val outcome: ParseOutcome.Parsed,
    ) : RepairValidation

    public data class Invalid(
        val reason: String,
    ) : RepairValidation
}

/**
 * Applies and validates a candidate patch. Validation is the authority: the
 * patch must (1) stay in the source bounds, (2) be minimal (single-line edits,
 * bounded count), (3) make `parseStrict` succeed, and (4) keep the renderer →
 * parser block signature stable.
 */
public object ParseRepairValidator {
    private const val MAX_EDITS = 10

    public fun validate(
        source: String,
        edits: List<RepairEdit>,
        parser: AsciiDocParser = AsciiDocParser(),
    ): RepairValidation {
        if (edits.isEmpty()) return RepairValidation.Invalid("empty patch")
        if (edits.size > MAX_EDITS) return RepairValidation.Invalid("patch too large (${edits.size} edits)")

        val lines = source.lines().toMutableList()
        val ordered = edits.sortedByDescending { it.line }
        for (edit in ordered) {
            if (edit.replacement.contains('\n')) {
                return RepairValidation.Invalid("edit at line ${edit.line} is not single-line")
            }
            val min = if (edit.operation == RepairOperation.INSERT) 1 else 1
            val max = if (edit.operation == RepairOperation.INSERT) lines.size + 1 else lines.size
            if (edit.line < min || edit.line > max) {
                return RepairValidation.Invalid("edit line ${edit.line} out of bounds 1..$max")
            }
            when (edit.operation) {
                RepairOperation.INSERT -> lines.add(edit.line - 1, edit.replacement)
                RepairOperation.REPLACE -> lines[edit.line - 1] = edit.replacement
                RepairOperation.DELETE -> lines.removeAt(edit.line - 1)
            }
        }
        val repairedSource = lines.joinToString("\n")

        val strict = parser.parseStrict(repairedSource)
        if (strict !is ParseOutcome.Parsed) {
            val errors = (strict as? ParseOutcome.Failed)?.diagnostics.orEmpty()
            return RepairValidation.Invalid(
                "repaired source still has errors: ${errors.joinToString { "${it.construct}@${it.line}" }}",
            )
        }

        val renderer: ArticleRenderer =
            if (strict.article.frontmatter.isJbakeNative) JbakeNativeRenderer() else AsciiDocRenderer()
        val rendered = renderer.render(strict.article)
        val reparsed = parser.parse(rendered)
        val before = DocumentTranslator.structureSignature(strict.article.blocks)
        val after = DocumentTranslator.structureSignature(reparsed.blocks)
        if (before != after) {
            return RepairValidation.Invalid("renderer/parser round-trip changed the block signature")
        }
        return RepairValidation.Valid(repairedSource, strict)
    }

    public fun signatureKey(source: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/** In-memory cache of the assistant proposal, keyed by source hash + diagnostics. */
public class ParseRepairCache {
    private val entries = mutableMapOf<String, ParseRepairResult>()

    public fun key(
        source: String,
        diagnostics: List<ParseDiagnostic>,
    ): String {
        val shape = diagnostics.joinToString("|") { "${it.line}:${it.construct}:${it.severity}" }
        return ParseRepairValidator.signatureKey(source) + ":" + ParseRepairValidator.signatureKey(shape)
    }

    public fun getOrPropose(
        key: String,
        propose: () -> ParseRepairResult,
    ): ParseRepairResult = entries.getOrPut(key) { propose() }

    public fun size(): Int = entries.size
}

/**
 * Phase-1 pipeline: deterministic strict parse → assisted repair (on ERROR) →
 * validation. A valid repair is returned as [ParseRepairOutcome.Parsed] with
 * `repaired = true`; anything else is [ParseRepairOutcome.Failed] carrying the
 * original diagnostics. No translation happens here.
 */
public class ParseRepairPipeline(
    private val port: ParseRepairPort,
    private val parser: AsciiDocParser = AsciiDocParser(),
    private val cache: ParseRepairCache = ParseRepairCache(),
) {
    public fun repair(source: String): ParseRepairOutcome =
        when (val strict = parser.parseStrict(source)) {
            is ParseOutcome.Parsed -> ParseRepairOutcome.Parsed(strict.article, strict.diagnostics, repaired = false)
            is ParseOutcome.Failed -> {
                val key = cache.key(source, strict.diagnostics)
                val proposal = cache.getOrPropose(key) { port.propose(source, strict.diagnostics) }
                when (proposal) {
                    is ParseRepairResult.Patch -> {
                        when (val validation = ParseRepairValidator.validate(source, proposal.edits, parser)) {
                            is RepairValidation.Valid ->
                                ParseRepairOutcome.Parsed(
                                    validation.outcome.article,
                                    strict.diagnostics + validation.outcome.diagnostics,
                                    repaired = true,
                                )
                            is RepairValidation.Invalid ->
                                ParseRepairOutcome.Failed(strict.diagnostics, "repair rejected: ${validation.reason}")
                        }
                    }
                    ParseRepairResult.NoRepair -> ParseRepairOutcome.Failed(strict.diagnostics, "no repair proposed")
                    is ParseRepairResult.Failure -> ParseRepairOutcome.Failed(strict.diagnostics, proposal.reason)
                }
            }
        }
}
