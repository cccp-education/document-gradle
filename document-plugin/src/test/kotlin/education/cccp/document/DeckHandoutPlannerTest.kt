// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.io.File

class DeckHandoutPlannerTest {
    @Test
    fun `parse format defaults to pdf and accepts html`() {
        assertThat(DeckHandoutPlanner.parseFormat(null)).isEqualTo(DocumentFormat.PDF)
        assertThat(DeckHandoutPlanner.parseFormat("  ")).isEqualTo(DocumentFormat.PDF)
        assertThat(DeckHandoutPlanner.parseFormat("pdf")).isEqualTo(DocumentFormat.PDF)
        assertThat(DeckHandoutPlanner.parseFormat("HTML")).isEqualTo(DocumentFormat.HTML)
        assertThat(DeckHandoutPlanner.parseFormat("html5")).isEqualTo(DocumentFormat.HTML)
    }

    @Test
    fun `parse format rejects unsupported formats`() {
        assertThatThrownBy { DeckHandoutPlanner.parseFormat("epub") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("unsupported handout format")
    }

    @Test
    fun `resolve derives the output name from the source and format`() {
        val source = File("slides/misc/capsule-feed-demo-fr_en-deck.adoc")
        val outputDir = File("build/docs/document/handout")

        val target = DeckHandoutPlanner.resolve(source, DocumentFormat.PDF, null, outputDir)

        assertThat(target.source).isEqualTo(source)
        assertThat(target.format).isEqualTo(DocumentFormat.PDF)
        assertThat(target.output).isEqualTo(File(outputDir, "capsule-feed-demo-fr_en-deck.pdf"))
    }

    @Test
    fun `resolve keeps an explicit output path`() {
        val source = File("deck.adoc")
        val explicit = File("out/custom.pdf")

        val target = DeckHandoutPlanner.resolve(source, DocumentFormat.PDF, explicit, File("ignored"))

        assertThat(target.output).isEqualTo(explicit)
    }

    @Test
    fun `resolve rejects non adoc sources and unsupported formats`() {
        assertThatThrownBy {
            DeckHandoutPlanner.resolve(File("deck.html"), DocumentFormat.PDF, null, File("out"))
        }.isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("must be an .adoc")

        assertThatThrownBy {
            DeckHandoutPlanner.resolve(File("deck.adoc"), DocumentFormat.EPUB, null, File("out"))
        }.isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("not supported")
    }
}
