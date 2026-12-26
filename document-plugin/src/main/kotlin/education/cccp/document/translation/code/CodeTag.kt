// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.code

import education.cccp.document.translation.PivotBlock

/**
 * US-1 DOC-TRANSLATION-PIPELINE — the **code tag** domain object.
 *
 * An AsciiDoc `[source,<lang>]` block (`PivotBlock.Source`) is code: it is never
 * sent to the translation model as prose. Its **comments** are prose, though.
 * `CodeTag` attaches the language syntax tree (US-2 adapters), extracts the
 * comment text spans and re-injects their translation **without touching the
 * code bytes**.
 *
 * Pure domain: no LLM, no Gradle, no I/O.
 */
public enum class CodeLanguage(
    public val id: String,
    public val aliases: Set<String>,
) {
    KOTLIN("kotlin", setOf("kt", "kts")),
    JAVA("java", setOf()),
    GROOVY("groovy", setOf("gradle")),
    BASH("bash", setOf("sh", "shell", "zsh")),
    YAML("yaml", setOf("yml")),
    PROPERTIES("properties", setOf()),
    UNKNOWN("unknown", setOf()),
    ;

    public companion object {
        public fun from(raw: String?): CodeLanguage {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { normalized == it.id || normalized in it.aliases } ?: UNKNOWN
        }

        public fun isSupported(language: CodeLanguage): Boolean = language != UNKNOWN
    }
}

/** Half-open offsets into [CodeTag.raw]; they cover the **comment text only**, not its markers. */
public data class TextSpan(
    val start: Int,
    val end: Int,
) {
    init {
        require(start >= 0) { "span start must be >= 0" }
        require(start <= end) { "span start must be <= span end" }
    }
}

public enum class CommentKind { LINE, BLOCK, DOC }

/**
 * A translatable comment leaf. [text] is exactly `raw.substring(span.start, span.end)`
 * (no comment markers), so the reinjector is the identity when no translation is
 * supplied.
 */
public data class CodeComment(
    val id: String,
    val kind: CommentKind,
    val span: TextSpan,
    val text: String,
    val translatable: Boolean = true,
) {
    init {
        require(id.isNotBlank()) { "comment id must not be blank" }
        require(span.end - span.start == text.length) {
            "comment text length must match its span (span=${span.start}..${span.end}, text=${text.length})"
        }
    }
}

public enum class CodeTagStatus { NO_COMMENTS, TRANSLATABLE, PRESERVED, BROKEN }

/**
 * An AsciiDoc code block as a domain object. [comments] are sorted by span and
 * never overlap; [status] is set by the extraction step (US-2) or by
 * [forSource] when the language has no adapter.
 */
public data class CodeTag(
    val language: CodeLanguage,
    val raw: String,
    val comments: List<CodeComment> = emptyList(),
    val status: CodeTagStatus,
) {
    init {
        comments.forEach { require(it.span.end <= raw.length) { "comment span out of raw bounds" } }
        comments.zipWithNext().forEach { (a, b) ->
            require(a.span.end <= b.span.start) { "comments must be sorted and must not overlap" }
        }
    }

    val hasTranslatableComments: Boolean get() = comments.any { it.translatable }

    public companion object {
        /**
         * Wraps a source block. A language with no JVM adapter is `PRESERVED`
         * (never sent to the model); a supported language starts `NO_COMMENTS`
         * until the extractor runs.
         */
        public fun forSource(source: PivotBlock.Source): CodeTag {
            val language = CodeLanguage.from(source.language)
            return CodeTag(
                language = language,
                raw = source.content,
                status =
                    if (CodeLanguage.isSupported(language)) {
                        CodeTagStatus.NO_COMMENTS
                    } else {
                        CodeTagStatus.PRESERVED
                    },
            )
        }
    }
}

/** Marker returned by a language adapter; US-2 will carry a real syntax tree. */
public data class CodeSyntaxTree(
    val language: CodeLanguage,
    val raw: String,
)

public sealed interface CodeSyntaxTreeResult {
    public data class Parsed(
        val tree: CodeSyntaxTree,
    ) : CodeSyntaxTreeResult

    public data class Failure(
        val reason: String,
    ) : CodeSyntaxTreeResult
}

public fun interface CodeSyntaxTreePort {
    public fun parse(tag: CodeTag): CodeSyntaxTreeResult
}

public fun interface CodeCommentExtractor {
    public fun extract(
        tag: CodeTag,
        tree: CodeSyntaxTree,
    ): List<CodeComment>
}

public fun interface CodeCommentReinjector {
    public fun apply(
        raw: String,
        comments: List<CodeComment>,
        translations: Map<String, String>,
    ): String
}

/**
 * Span-based reinjection: replaces only the comment text spans, from the end so
 * earlier offsets stay valid. Code outside the spans is byte-identical.
 */
public object SpanCodeCommentReinjector : CodeCommentReinjector {
    override fun apply(
        raw: String,
        comments: List<CodeComment>,
        translations: Map<String, String>,
    ): String {
        comments.forEach {
            require(it.span.end <= raw.length) { "comment span out of raw bounds" }
            require(raw.substring(it.span.start, it.span.end) == it.text) {
                "comment span does not cover its text"
            }
        }
        var result = raw
        comments
            .sortedByDescending { it.span.start }
            .forEach { comment ->
                val replacement = translations[comment.id] ?: comment.text
                result = result.replaceRange(comment.span.start, comment.span.end, replacement)
            }
        return result
    }
}
