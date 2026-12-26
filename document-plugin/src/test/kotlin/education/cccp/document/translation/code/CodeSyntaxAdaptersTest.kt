// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.code

import education.cccp.document.translation.PivotBlock
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * US-2 DOC-TRANSLATION-PIPELINE — JVM comment adapters. No LLM, no network.
 */
class CodeSyntaxAdaptersTest {
    private fun tag(
        language: String,
        raw: String,
    ): CodeTag = CodeTagFactory().build(PivotBlock.Source(language, raw))

    @Test
    fun `kotlin line comment is extracted`() {
        val tag = tag("kotlin", "val x = 1 // greeting\n")

        assertEquals(CodeTagStatus.TRANSLATABLE, tag.status)
        assertEquals(1, tag.comments.size)
        assertEquals(CommentKind.LINE, tag.comments[0].kind)
        assertEquals("greeting", tag.comments[0].text)
        assertTrue(tag.comments[0].translatable)
    }

    @Test
    fun `block and doc comments keep their kind`() {
        val tag = tag("kotlin", "/* block */\n/** doc */\n")

        assertEquals(2, tag.comments.size)
        assertEquals(CommentKind.BLOCK, tag.comments[0].kind)
        assertEquals(CommentKind.DOC, tag.comments[1].kind)
        assertEquals(" block ", tag.comments[0].text)
        assertEquals(" doc ", tag.comments[1].text)
    }

    @Test
    fun `a line comment marker inside a string is not a comment`() {
        val tag = tag("kotlin", "val url = \"http://example.com\" // the link\n")

        assertEquals(1, tag.comments.size)
        assertEquals("the link", tag.comments[0].text)
    }

    @Test
    fun `a triple quoted string is skipped`() {
        val tag = tag("kotlin", "val s = \"\"\"a // b\n/* c */\"\"\"\n// real\n")

        assertEquals(1, tag.comments.size)
        assertEquals("real", tag.comments[0].text)
    }

    @Test
    fun `java and groovy share the c-style lexer`() {
        val java = tag("java", "int x = 1; // one\n/* two */\n")
        assertEquals(2, java.comments.size)
        assertEquals("one", java.comments[0].text)

        val groovy = tag("groovy", "def x = 1 // three\n")
        assertEquals("three", groovy.comments[0].text)
    }

    @Test
    fun `bash hash comment is line based`() {
        val tag = tag("bash", "echo hi # spoken\necho '# not a comment'\n")

        assertEquals(1, tag.comments.size)
        assertEquals("spoken", tag.comments[0].text)
    }

    @Test
    fun `yaml hash comment after a value`() {
        val tag = tag("yaml", "key: value # yaml note\nother: '# not'\n")

        assertEquals(1, tag.comments.size)
        assertEquals("yaml note", tag.comments[0].text)
    }

    @Test
    fun `properties comment only at line start`() {
        val tag = tag("properties", "# header\n! bang\nkey=value!x\n")

        assertEquals(2, tag.comments.size)
        assertEquals("header", tag.comments[0].text)
        assertEquals("bang", tag.comments[1].text)
    }

    @Test
    fun `unknown language is preserved and never parsed`() {
        val tag = tag("mermaid", "graph TD\n%% note\n")

        assertEquals(CodeTagStatus.PRESERVED, tag.status)
        assertTrue(tag.comments.isEmpty())
    }

    @Test
    fun `a source without comments stays no-comments`() {
        val tag = tag("kotlin", "val x = 1\n")

        assertEquals(CodeTagStatus.NO_COMMENTS, tag.status)
    }

    @Test
    fun `a comment without letters is preserved`() {
        val tag = tag("kotlin", "val x = 1 // ***\n")

        assertEquals(CodeTagStatus.PRESERVED, tag.status)
        assertFalse(tag.comments.single().translatable)
    }

    @Test
    fun `comment ids are stable across builds`() {
        val first = tag("kotlin", "// hello\n").comments.single()
        val second = tag("kotlin", "// hello\n").comments.single()

        assertEquals(first.id, second.id)
    }

    @Test
    fun `reinjection with no translation is the identity`() {
        val raw = "val x = 1 // note\n/* block */\n"
        val tag = tag("kotlin", raw)

        assertEquals(raw, SpanCodeCommentReinjector.apply(raw, tag.comments, emptyMap()))
    }

    @Test
    fun `reinjection replaces only the comment text`() {
        val raw = "val x = 1 // note\n"
        val tag = tag("kotlin", raw)
        val comment = tag.comments.single()

        val translated = SpanCodeCommentReinjector.apply(raw, tag.comments, mapOf(comment.id to "remarque"))

        assertEquals("val x = 1 // remarque\n", translated)
    }
}
