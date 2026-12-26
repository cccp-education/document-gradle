// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class TranslationSourceFallbackGuardTest {
    private val parser = AsciiDocParser()

    @Test
    fun `a French prose block returned unchanged is rejected`() {
        val source = "= Bonjour le monde\n\nUn paragraphe avec le texte.\n"

        assertThatThrownBy {
            guard(source, source)
        }.isInstanceOf(TranslationException::class.java)
            .hasMessageContaining("returned the source text unchanged")
            .hasMessageContaining("block[0]")
    }

    @Test
    fun `a translated prose block is accepted`() {
        val source = "= Bonjour le monde\n\nUn paragraphe avec le texte.\n"
        val translated = "= مرحبا بالعالم\n\nفقرة مع النص.\n"

        assertThatCode {
            guard(source, translated)
        }.doesNotThrowAnyException()
    }

    @Test
    fun `an untouched code block is allowed`() {
        val source =
            """
            = OpenCode

            [source,kotlin]
            ----
            val x = 1
            ----
            """.trimIndent()

        assertThatCode {
            guard(source, source)
        }.doesNotThrowAnyException()
    }

    @Test
    fun `an untouched French PlantUML label is rejected`() {
        val source =
            """
            = Stack

            [plantuml,stack,svg]
            ----
            @startuml
            title Bonjour le monde
            @enduml
            ----
            """.trimIndent()

        assertThatThrownBy {
            guard(source, source)
        }.isInstanceOf(TranslationException::class.java)
            .hasMessageContaining("returned the source text unchanged")
    }

    @Test
    fun `an untouched non-prose PlantUML tree is allowed`() {
        // A salt UI mockup is code, not prose: the directory `en` must not make it
        // look like French text (cccp.education vi/0095 block 8).
        val source =
            """
            = Arborescence

            [plantuml]
            ----
            @startuml
            @startsalt
            {
            {T
            + projet-jbake
            ++ content
            +++ en
            +++ fr
            }
            }
            @endsalt
            @enduml
            ----
            """.trimIndent()

        assertThatCode {
            guard(source, source)
        }.doesNotThrowAnyException()
    }

    @Test
    fun `an untouched French PlantUML note is rejected`() {
        val source =
            """
            = Stack

            [plantuml]
            ----
            @startuml
            note right of A
              Avec fine-tune intégré.
              Zéro prompt engineering.
            end note
            @enduml
            ----
            """.trimIndent()

        assertThatThrownBy {
            guard(source, source)
        }.isInstanceOf(TranslationException::class.java)
            .hasMessageContaining("returned the source text unchanged")
    }

    @Test
    fun `an untouched French PlantUML sequence message is rejected`() {
        val source =
            """
            = Stack

            [plantuml]
            ----
            @startuml
            A -> B : Lance le terminal
            @enduml
            ----
            """.trimIndent()

        assertThatThrownBy {
            guard(source, source)
        }.isInstanceOf(TranslationException::class.java)
            .hasMessageContaining("returned the source text unchanged")
    }

    @Test
    fun `a brand-only title returned unchanged is allowed`() {
        val source = "= OpenCode\n"

        assertThatCode {
            guard(source, source)
        }.doesNotThrowAnyException()
    }

    private fun guard(
        source: String,
        rendered: String,
    ) {
        TranslationSourceFallbackGuard.requireNoSourceFallback(
            sourceArticle = parser.parse(source),
            renderedContent = rendered,
            sourceLanguage = "fr",
            targetLanguage = "ar",
            articleLabel = "fixture.adoc",
            parser = parser,
        )
    }
}
