// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.code

import education.cccp.document.translation.PivotBlock
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * US-1 DOC-TRANSLATION-PIPELINE — the `CodeTag` domain object. No LLM, no
 * language adapter: only the spans, statuses and byte-identical reinjection.
 */
class CodeTagTest {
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
    fun `language aliases are normalised`() {
        assertEquals(CodeLanguage.KOTLIN, CodeLanguage.from("kt"))
        assertEquals(CodeLanguage.KOTLIN, CodeLanguage.from("Kotlin"))
        assertEquals(CodeLanguage.BASH, CodeLanguage.from("sh"))
        assertEquals(CodeLanguage.GROOVY, CodeLanguage.from("gradle"))
        assertEquals(CodeLanguage.YAML, CodeLanguage.from("yml"))
        assertEquals(CodeLanguage.UNKNOWN, CodeLanguage.from("mermaid"))
    }

    @Test
    fun `a supported source is a code tag without comments`() {
        val tag = CodeTag.forSource(PivotBlock.Source("kotlin", "val x = 1", "[source,kotlin]"))

        assertEquals(CodeLanguage.KOTLIN, tag.language)
        assertEquals(CodeTagStatus.NO_COMMENTS, tag.status)
        assertFalse(tag.hasTranslatableComments)
    }

    @Test
    fun `an unsupported source is preserved`() {
        val tag = CodeTag.forSource(PivotBlock.Source("mermaid", "graph TD", "[source,mermaid]"))

        assertEquals(CodeLanguage.UNKNOWN, tag.language)
        assertEquals(CodeTagStatus.PRESERVED, tag.status)
    }

    @Test
    fun `a comment text must match its span`() {
        assertThrows<IllegalArgumentException> {
            CodeComment("c", CommentKind.LINE, TextSpan(3, 17), "x")
        }
    }

    @Test
    fun `comments must not overlap`() {
        val overlapping = CodeComment("c3", CommentKind.LINE, TextSpan(10, 15), "tradu")

        assertThrows<IllegalArgumentException> {
            CodeTag(CodeLanguage.KOTLIN, raw, listOf(todo, overlapping), CodeTagStatus.TRANSLATABLE)
        }
    }

    @Test
    fun `a comment span cannot exceed the raw text`() {
        val outOfBounds = CodeComment("c3", CommentKind.LINE, TextSpan(190, 200), "0123456789")

        assertThrows<IllegalArgumentException> {
            CodeTag(CodeLanguage.KOTLIN, raw, listOf(outOfBounds), CodeTagStatus.TRANSLATABLE)
        }
    }

    @Test
    fun `reinjecting without translations is the identity`() {
        val tag = CodeTag(CodeLanguage.KOTLIN, raw, listOf(todo, note), CodeTagStatus.TRANSLATABLE)

        assertEquals(raw, SpanCodeCommentReinjector.apply(raw, tag.comments, emptyMap()))
    }

    @Test
    fun `reinjecting translations changes only the comments`() {
        val tag = CodeTag(CodeLanguage.KOTLIN, raw, listOf(todo, note), CodeTagStatus.TRANSLATABLE)

        val result =
            SpanCodeCommentReinjector.apply(
                raw,
                tag.comments,
                mapOf("c1" to "À FAIRE : traduire", "c2" to "remarque"),
            )

        assertTrue(result.contains("// À FAIRE : traduire"))
        assertTrue(result.contains("// remarque"))
        assertTrue(result.contains("val x = 1"), "the code must stay byte-identical")
        assertFalse(result.contains("TODO: traduire"))
    }

    @Test
    fun `a reinjector rejects a span that does not cover its text`() {
        val inconsistent = CodeComment("c3", CommentKind.LINE, TextSpan(3, 14), "autre texte")

        assertThrows<IllegalArgumentException> {
            SpanCodeCommentReinjector.apply(raw, listOf(inconsistent), emptyMap())
        }
    }
}
