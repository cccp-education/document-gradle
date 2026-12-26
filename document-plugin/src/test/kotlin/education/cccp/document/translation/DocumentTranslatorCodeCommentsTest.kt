// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService
import education.cccp.document.translation.code.CodeCommentReinjector
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * US-6 DOC-TRANSLATION-PIPELINE — phase 3 orchestration: only the comments of a
 * `[source,<lang>]` block are translated, the code is byte-identical outside the
 * comments, and a failed comment marks the owning block `PENDING`.
 */
class DocumentTranslatorCodeCommentsTest {
    private val source =
        """= Code
date=2026-12-11
type=post
status=published
~~~~~~

[source,kotlin]
----
// TODO: traduire
val x = 1
/* note
   multi-ligne */
----
"""

    @Test
    fun `kotlin comments are translated while the code stays byte-identical`() {
        val result = DocumentTranslator(CommentTranslationService()).translate(source, "fr", "en")

        assertTrue(result.contains("// À FAIRE"), result)
        assertTrue(result.contains("note traduite"), result)
        assertTrue(result.contains("val x = 1"), "the code line must stay byte-identical: $result")
        assertFalse(result.contains("val x = 1 [EN]"), "the code must never be sent to the model: $result")
    }

    @Test
    fun `a multi-line answer for a line comment is collapsed before reinjection`() {
        val service =
            object : TranslationService {
                override fun translate(request: TranslationRequest): TranslationResult =
                    if (request.sourceText.contains("TODO")) {
                        TranslationResult.Success("traduit\nsur deux lignes")
                    } else {
                        TranslationResult.Success(request.sourceText)
                    }
            }

        val result = DocumentTranslator(service).translate(source, "fr", "en")

        assertTrue(result.contains("// traduit sur deux lignes\n"), result)
        assertFalse(result.contains("// traduit\nsur"), result)
        assertTrue(result.contains("val x = 1"), result)
    }

    @Test
    fun `a failed comment marks the owning block as pending`() {
        val service =
            object : TranslationService {
                override fun translate(request: TranslationRequest): TranslationResult =
                    if (request.sourceText.contains("TODO")) {
                        TranslationResult.Failure("refusal")
                    } else {
                        TranslationResult.Success(request.sourceText)
                    }
            }

        val outcome = DocumentTranslator(service).translateOutcome(source, "fr", "en")

        assertTrue(outcome.trace.translationFailures.contains("0"), "${outcome.trace.translationFailures}")
    }

    @Test
    fun `an unsupported language is preserved without any model call`() {
        val calls = AtomicInteger(0)
        val service =
            object : TranslationService {
                override fun translate(request: TranslationRequest): TranslationResult {
                    calls.incrementAndGet()
                    return TranslationResult.Success(request.sourceText)
                }
            }
        val mermaid =
            """= Code
date=2026-12-11
type=post
status=published
~~~~~~

[source,mermaid]
----
graph TD
%% note en francais
----
"""

        DocumentTranslator(service).translate(mermaid, "fr", "en")

        assertEquals(0, calls.get(), "an unsupported language must never reach the model")
    }

    @Test
    fun `a reinjector that changes code bytes is rejected`() {
        val corrupting =
            CodeCommentReinjector { raw, _, _ -> raw.replace("val x = 1", "val x = 2") }

        assertThrows<IllegalArgumentException> {
            DocumentTranslator(CommentTranslationService(), codeCommentReinjector = corrupting).translate(source, "fr", "en")
        }
    }

    private class CommentTranslationService : TranslationService {
        override fun translate(request: TranslationRequest): TranslationResult =
            when {
                request.sourceText == "TODO: traduire" -> TranslationResult.Success("À FAIRE")
                request.sourceText.contains("multi-ligne") -> TranslationResult.Success("note traduite")
                else -> TranslationResult.Success(request.sourceText)
            }
    }
}
