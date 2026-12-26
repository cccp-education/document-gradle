// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * US-6 DOC-TRANSLATION-PIPELINE — phase 3 BDD. Deterministic fakes: no LLM, no
 * network, no Gradle.
 */
class CodeCommentTranslationSteps {
    private var document: String = ""
    private var translated: String = ""
    private var calls: AtomicInteger = AtomicInteger(0)

    @Given("a document with a Kotlin source block and comments")
    fun `a document with a kotlin source block and comments`() {
        document =
            """= Code
date=2026-12-11
type=post
status=published
~~~~~~

[source,kotlin]
----
// TODO: traduire
val x = 1
----
"""
    }

    @Given("a document with a Mermaid source block")
    fun `a document with a mermaid source block`() {
        document =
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
    }

    @When("I translate the document to {string} with the comment translator")
    fun `i translate the document with the comment translator`(targetLanguage: String) {
        calls = AtomicInteger(0)
        val service =
            object : TranslationService {
                override fun translate(request: TranslationRequest): TranslationResult {
                    calls.incrementAndGet()
                    return when {
                        request.sourceText == "TODO: traduire" -> TranslationResult.Success("À FAIRE")
                        else -> TranslationResult.Success(request.sourceText)
                    }
                }
            }
        translated = DocumentTranslator(service).translate(document, "fr", targetLanguage)
    }

    @When("I translate the document to {string} with the multi-line translator")
    fun `i translate the document with the multi-line translator`(targetLanguage: String) {
        calls = AtomicInteger(0)
        val service =
            object : TranslationService {
                override fun translate(request: TranslationRequest): TranslationResult =
                    if (request.sourceText.contains("TODO")) {
                        TranslationResult.Success("traduit\nsur deux lignes")
                    } else {
                        TranslationResult.Success(request.sourceText)
                    }
            }
        translated = DocumentTranslator(service).translate(document, "fr", targetLanguage)
    }

    @When("I translate the document to {string} with the counting translator")
    fun `i translate the document with the counting translator`(targetLanguage: String) {
        calls = AtomicInteger(0)
        val service =
            object : TranslationService {
                override fun translate(request: TranslationRequest): TranslationResult {
                    calls.incrementAndGet()
                    return TranslationResult.Success(request.sourceText)
                }
            }
        translated = DocumentTranslator(service).translate(document, "fr", targetLanguage)
    }

    @Then("the translated document contains {string}")
    fun `the translated document contains`(expected: String) {
        assertTrue(translated.contains(expected), "expected '$expected' in:\n$translated")
    }

    @Then("the translated document does not contain {string}")
    fun `the translated document does not contain`(unexpected: String) {
        assertFalse(translated.contains(unexpected), "did not expect '$unexpected' in:\n$translated")
    }

    @Then("the translator was called {int} times")
    fun `the translator was called times`(expected: Int) {
        assertEquals(expected, calls.get())
    }
}
