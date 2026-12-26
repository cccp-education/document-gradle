// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.code

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals

/**
 * US-6 DOC-TRANSLATION-PIPELINE — phase 3 safety of a translated code comment.
 * No LLM, no language adapter.
 */
class CodeCommentTranslationTest {
    private val raw = "// TODO: traduire\nval x = 1\n// note\n"

    private val todo =
        CodeComment(
            id = "c1",
            kind = CommentKind.LINE,
            span = TextSpan(3, 17),
            text = "TODO: traduire",
        )
    private val note =
        CodeComment(
            id = "c2",
            kind = CommentKind.LINE,
            span = TextSpan(31, 35),
            text = "note",
        )

    @Test
    fun `a line comment answer cannot break the following code line`() {
        assertEquals("ligne 1 ligne 2", CodeCommentSanitizer.sanitize(CommentKind.LINE, "ligne 1\nligne 2"))
    }

    @Test
    fun `a block comment answer cannot close the block early`() {
        assertEquals(
            "note * / fin",
            CodeCommentSanitizer.sanitize(CommentKind.BLOCK, "note */ fin"),
        )
    }

    @Test
    fun `a sanitized line comment is trimmed`() {
        assertEquals("note", CodeCommentSanitizer.sanitize(CommentKind.LINE, "  note  "))
    }

    @Test
    fun `reinjection keeps the surrounding whitespace of a block comment`() {
        assertEquals(
            " note traduite ",
            CodeCommentSanitizer.forReinjection(" note\n   texte ", "note traduite", CommentKind.BLOCK),
        )
    }

    @Test
    fun `a blank comment answer keeps the source`() {
        assertEquals(
            " texte ",
            CodeCommentSanitizer.forReinjection(" texte ", "   ", CommentKind.BLOCK),
        )
    }

    @Test
    fun `the integrity guard accepts a span-based reinjection`() {
        val translations = mapOf("c1" to "À FAIRE : traduire", "c2" to "remarque")
        val translated = SpanCodeCommentReinjector.apply(raw, listOf(todo, note), translations)

        CodeReinjectionIntegrity.requireCodePreserved(raw, translated, listOf(todo, note), translations)
    }

    @Test
    fun `the integrity guard rejects a reinjection that moves code bytes`() {
        val translations = mapOf("c1" to "À FAIRE : traduire")
        val corrupted = "// À FAIRE : traduire\nval x = 2\n// note\n"

        assertThrows<IllegalArgumentException> {
            CodeReinjectionIntegrity.requireCodePreserved(raw, corrupted, listOf(todo), translations)
        }
    }

    @Test
    fun `the integrity guard accepts an identity reinjection`() {
        CodeReinjectionIntegrity.requireCodePreserved(raw, raw, listOf(todo, note), emptyMap())
    }
}
