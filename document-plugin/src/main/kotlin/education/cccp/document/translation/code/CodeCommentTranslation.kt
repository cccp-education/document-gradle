// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.code

/**
 * US-6 DOC-TRANSLATION-PIPELINE — phase 3 safety for code comments.
 *
 * A translated comment is prose, but it is reinjected **inside** a code block.
 * A model answer can therefore break the surrounding code if it carries a line
 * break (a `//` comment would then terminate early) or the block comment
 * terminator. The sanitizer is the deterministic guard applied *before*
 * reinjection; the code around the comment is never sent to the model and never
 * rewritten.
 *
 * Pure domain: no LLM, no Gradle, no I/O.
 */
public object CodeCommentSanitizer {
    private val lineBreaks = Regex("\\R+")
    private const val BLOCK_END = "*/"
    private const val SAFE_BLOCK_END = "* /"

    public fun sanitize(
        kind: CommentKind,
        text: String,
    ): String =
        when (kind) {
            // A LINE comment covers a single source line: a multi-line answer
            // would leave the following lines outside the comment.
            CommentKind.LINE -> text.replace(lineBreaks, " ").trim()
            // A BLOCK/DOC comment already spans lines; only the terminator can
            // end it early.
            CommentKind.BLOCK, CommentKind.DOC -> text.replace(BLOCK_END, SAFE_BLOCK_END).trim()
        }

    /**
     * Sanitizes [translation] and keeps the surrounding whitespace of the
     * original comment text (the span of a block comment includes the spaces and
     * newline inside the markers). A blank answer keeps the source.
     */
    public fun forReinjection(
        original: String,
        translation: String,
        kind: CommentKind,
    ): String {
        val sanitized = sanitize(kind, translation)
        if (sanitized.isBlank()) return original
        val leading = original.takeWhile { it.isWhitespace() }
        val trailing = original.takeLastWhile { it.isWhitespace() }
        return leading + sanitized + trailing
    }
}

/**
 * US-6 DOC-TRANSLATION-PIPELINE — the phase-3 invariant: **code bytes outside
 * the comments are identical**. The reinjector replaces only the comment spans;
 * this guard reconstructs the expected output from the original raw text and
 * the sanitized translations, and fails if a byte outside the spans moved.
 *
 * It is deliberately independent of [SpanCodeCommentReinjector]: a future
 * reinjector (or a custom one injected for tests) cannot silently corrupt the
 * code without failing this check.
 */
public object CodeReinjectionIntegrity {
    public fun requireCodePreserved(
        raw: String,
        translated: String,
        comments: List<CodeComment>,
        translations: Map<String, String>,
    ) {
        var rawCursor = 0
        var translatedCursor = 0
        comments.sortedBy { it.span.start }.forEach { comment ->
            val code = raw.substring(rawCursor, comment.span.start)
            require(translated.startsWith(code, translatedCursor)) {
                "code outside comments changed at offset $translatedCursor"
            }
            translatedCursor += code.length
            val replacement = translations[comment.id] ?: comment.text
            require(translated.startsWith(replacement, translatedCursor)) {
                "comment '${comment.id}' was not reinjected verbatim"
            }
            translatedCursor += replacement.length
            rawCursor = comment.span.end
        }
        val tail = raw.substring(rawCursor)
        require(translatedCursor + tail.length == translated.length && translated.endsWith(tail)) {
            "code outside comments changed at the tail"
        }
    }
}
