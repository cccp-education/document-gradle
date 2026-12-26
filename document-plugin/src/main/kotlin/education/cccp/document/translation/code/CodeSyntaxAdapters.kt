// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.code

import education.cccp.document.translation.PivotBlock
import java.security.MessageDigest

/**
 * US-2 DOC-TRANSLATION-PIPELINE — JVM-only syntax adapters.
 *
 * The pipeline never sends AsciiDoc syntax to the model: a `[source,<lang>]`
 * block is code, and only its **comments** are prose. These adapters extract the
 * comment text spans without any external parser dependency (a language-aware
 * lexer honours string literals, so a `//` inside a string is not a comment).
 *
 * Pure domain: no LLM, no Gradle, no I/O.
 *
 * Supported: Kotlin, Java, Groovy (C-style `//`, `/* */`, `/** */`), Bash, YAML
 * (`#`), Properties (`#`/`!` at line start). An unsupported language stays
 * `PRESERVED` at the [CodeTag] level and never reaches these adapters.
 */
public object DefaultCodeSyntaxTreePort : CodeSyntaxTreePort {
    override fun parse(tag: CodeTag): CodeSyntaxTreeResult =
        when (tag.language) {
            CodeLanguage.UNKNOWN ->
                CodeSyntaxTreeResult.Failure(
                    "no JVM syntax adapter for '${tag.language.id}'",
                )
            else -> CodeSyntaxTreeResult.Parsed(CodeSyntaxTree(tag.language, tag.raw))
        }
}

public object DefaultCodeCommentExtractor : CodeCommentExtractor {
    override fun extract(
        tag: CodeTag,
        tree: CodeSyntaxTree,
    ): List<CodeComment> =
        when (tag.language) {
            CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.GROOVY ->
                CStyleCommentScanner(tag.language, tree.raw).scan()
            CodeLanguage.BASH, CodeLanguage.YAML ->
                HashCommentScanner(tag.language, tree.raw, properties = false).scan()
            CodeLanguage.PROPERTIES ->
                HashCommentScanner(tag.language, tree.raw, properties = true).scan()
            CodeLanguage.UNKNOWN -> emptyList()
        }
}

/**
 * Builds a [CodeTag] from a source block: wraps it, parses the language, extracts
 * the comment leaves and derives the status. A language tree failure marks the
 * tag `BROKEN` (the block is preserved, never translated).
 */
public class CodeTagFactory(
    private val port: CodeSyntaxTreePort = DefaultCodeSyntaxTreePort,
    private val extractor: CodeCommentExtractor = DefaultCodeCommentExtractor,
) {
    public fun build(source: PivotBlock.Source): CodeTag = build(CodeTag.forSource(source))

    public fun build(tag: CodeTag): CodeTag {
        if (tag.status == CodeTagStatus.PRESERVED) return tag
        return when (val result = port.parse(tag)) {
            is CodeSyntaxTreeResult.Failure -> tag.copy(status = CodeTagStatus.BROKEN)
            is CodeSyntaxTreeResult.Parsed -> {
                val comments = extractor.extract(tag, result.tree)
                tag.copy(
                    comments = comments,
                    status =
                        when {
                            comments.isEmpty() -> CodeTagStatus.NO_COMMENTS
                            comments.any { it.translatable } -> CodeTagStatus.TRANSLATABLE
                            else -> CodeTagStatus.PRESERVED
                        },
                )
            }
        }
    }
}

/** Stable, run-independent comment id: SHA-256 over language + span + text. */
internal fun stableCommentId(
    language: CodeLanguage,
    span: TextSpan,
    text: String,
): String {
    val payload = "${language.id}|${span.start}|${span.end}|$text"
    val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
    return digest.take(8).joinToString("") { "%02x".format(it) }
}

private fun isTranslatableComment(text: String): Boolean = text.any { it.isLetter() }

private class CStyleCommentScanner(
    private val language: CodeLanguage,
    private val raw: String,
) {
    fun scan(): List<CodeComment> {
        val comments = mutableListOf<CodeComment>()
        val n = raw.length
        var i = 0
        while (i < n) {
            val c = raw[i]
            when {
                c == '/' && i + 1 < n && raw[i + 1] == '/' -> {
                    val lineEnd = lineEnd(i)
                    val start = skipSpaces(i + 2, lineEnd)
                    add(comments, CommentKind.LINE, start, lineEnd)
                    i = lineEnd
                }
                c == '/' && i + 1 < n && raw[i + 1] == '*' -> {
                    val isDoc = i + 2 < n && raw[i + 2] == '*'
                    val contentStart = if (isDoc) i + 3 else i + 2
                    val close = raw.indexOf("*/", contentStart)
                    if (close < 0) {
                        // Unterminated block comment: never guess a span.
                        break
                    }
                    add(comments, if (isDoc) CommentKind.DOC else CommentKind.BLOCK, contentStart, close)
                    i = close + 2
                }
                c == '"' ->
                    i =
                        if (raw.startsWith("\"\"\"", i)) skipDelimited(i + 3, "\"\"\"") else skipQuoted(i, '"')
                c == '\'' ->
                    i =
                        if (raw.startsWith("'''", i)) skipDelimited(i + 3, "'''") else skipQuoted(i, '\'')
                else -> i++
            }
        }
        return comments
    }

    private fun lineEnd(from: Int): Int {
        val nl = raw.indexOf('\n', from)
        return if (nl < 0) raw.length else nl
    }

    private fun skipSpaces(
        from: Int,
        limit: Int,
    ): Int {
        var j = from
        while (j < limit && raw[j] == ' ') j++
        return j
    }

    private fun skipQuoted(
        open: Int,
        quote: Char,
    ): Int {
        var j = open + 1
        while (j < raw.length) {
            val c = raw[j]
            when {
                c == '\\' -> j += 2
                c == quote -> return j + 1
                c == '\n' -> return j
                else -> j++
            }
        }
        return raw.length
    }

    private fun skipDelimited(
        open: Int,
        delimiter: String,
    ): Int {
        val close = raw.indexOf(delimiter, open)
        return if (close < 0) raw.length else close + delimiter.length
    }

    private fun add(
        target: MutableList<CodeComment>,
        kind: CommentKind,
        start: Int,
        end: Int,
    ) {
        if (end <= start) return
        val text = raw.substring(start, end)
        target +=
            CodeComment(
                id = stableCommentId(language, TextSpan(start, end), text),
                kind = kind,
                span = TextSpan(start, end),
                text = text,
                translatable = isTranslatableComment(text),
            )
    }
}

private class HashCommentScanner(
    private val language: CodeLanguage,
    private val raw: String,
    private val properties: Boolean,
) {
    fun scan(): List<CodeComment> {
        val comments = mutableListOf<CodeComment>()
        val n = raw.length
        var i = 0
        var afterSpace = true
        var atLineStart = true
        while (i < n) {
            val c = raw[i]
            when {
                c == '\n' -> {
                    afterSpace = true
                    atLineStart = true
                    i++
                }
                properties && atLineStart && (c == '#' || c == '!') -> {
                    val end = lineEnd(i)
                    add(comments, CommentKind.LINE, skipSpaces(i + 1, end), end)
                    i = end
                }
                !properties && c == '#' && afterSpace -> {
                    val end = lineEnd(i)
                    add(comments, CommentKind.LINE, skipSpaces(i + 1, end), end)
                    i = end
                }
                c == '"' -> {
                    i = skipQuoted(i, '"')
                    afterSpace = false
                    atLineStart = false
                }
                c == '\'' -> {
                    i = skipQuoted(i, '\'')
                    afterSpace = false
                    atLineStart = false
                }
                c == ' ' || c == '\t' -> {
                    afterSpace = true
                    i++
                }
                else -> {
                    afterSpace = false
                    atLineStart = false
                    i++
                }
            }
        }
        return comments
    }

    private fun lineEnd(from: Int): Int {
        val nl = raw.indexOf('\n', from)
        return if (nl < 0) raw.length else nl
    }

    private fun skipSpaces(
        from: Int,
        limit: Int,
    ): Int {
        var j = from
        while (j < limit && (raw[j] == ' ' || raw[j] == '\t')) j++
        return j
    }

    private fun skipQuoted(
        open: Int,
        quote: Char,
    ): Int {
        var j = open + 1
        while (j < raw.length) {
            val c = raw[j]
            when {
                quote == '"' && c == '\\' -> j += 2
                c == quote -> return j + 1
                c == '\n' -> return j
                else -> j++
            }
        }
        return raw.length
    }

    private fun add(
        target: MutableList<CodeComment>,
        kind: CommentKind,
        start: Int,
        end: Int,
    ) {
        if (end <= start) return
        val text = raw.substring(start, end)
        target +=
            CodeComment(
                id = stableCommentId(language, TextSpan(start, end), text),
                kind = kind,
                span = TextSpan(start, end),
                text = text,
                translatable = isTranslatableComment(text),
            )
    }
}
