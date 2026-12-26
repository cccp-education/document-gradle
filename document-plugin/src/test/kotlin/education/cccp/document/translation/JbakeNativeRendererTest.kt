// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JbakeNativeRendererTest {
    private val parser = AsciiDocParser()
    private val renderer = JbakeNativeRenderer()

    @Test
    fun `renders jbake native header with document title author and date`() {
        val adoc =
            """
            = Test Article
            @CherOliv
            2020-01-15
            :jbake-type: post
            :jbake-status: published

            Body paragraph.
            """.trimIndent()

        val article = parser.parse(adoc)
        val rendered = renderer.render(article)

        assertTrue(
            rendered.startsWith("= Test Article"),
            "Expected header to start with document title, got: ${rendered.take(50)}",
        )
        assertTrue(
            rendered.contains("@CherOliv"),
            "Expected author line, got: ${rendered.take(100)}",
        )
        assertTrue(
            rendered.contains("2020-01-15"),
            "Expected date line, got: ${rendered.take(100)}",
        )
        assertTrue(
            rendered.contains(":jbake-type: post"),
            "Expected jbake-type attribute, got: ${rendered.take(200)}",
        )
        assertTrue(
            rendered.contains(":jbake-status: published"),
            "Expected jbake-status attribute, got: ${rendered.take(200)}",
        )
    }

    @Test
    fun `renders jbake native body blocks after header`() {
        val adoc =
            """
            = Test Article
            @CherOliv
            2020-01-15
            :jbake-type: post

            == First Section

            Paragraph text.

            [source,bash]
            ----
            echo hello
            ----
            """.trimIndent()

        val article = parser.parse(adoc)
        val rendered = renderer.render(article)

        assertTrue(
            rendered.contains("== First Section"),
            "Expected heading in body, got: ${rendered.take(200)}",
        )
        assertTrue(
            rendered.contains("Paragraph text."),
            "Expected paragraph in body, got: ${rendered.take(200)}",
        )
        assertTrue(
            rendered.contains("[source,bash]"),
            "Expected source block delimiter, got: ${rendered.take(300)}",
        )
        assertTrue(
            rendered.contains("echo hello"),
            "Expected source content, got: ${rendered.take(300)}",
        )
    }

    @Test
    fun `jbake native roundtrip preserves header and body structure`() {
        val adoc =
            """
            = Roundtrip Test
            @CherOliv
            2021-03-20
            :jbake-title: Roundtrip Test
            :jbake-type: post
            :jbake-status: published
            :jbake-date: 2021-03-20
            :summary: A test article

            == Heading

            Paragraph with text.
            """.trimIndent()

        val article = parser.parse(adoc)
        val rendered = renderer.render(article)
        val reparsed = parser.parse(rendered)

        assertEquals(article.frontmatter.title, reparsed.frontmatter.title)
        assertEquals(article.frontmatter.type, reparsed.frontmatter.type)
        assertEquals(article.frontmatter.status, reparsed.frontmatter.status)
        assertEquals(article.blocks.size, reparsed.blocks.size)
    }

    @Test
    fun `preserves extra jbake attributes like tags and summary`() {
        val adoc =
            """
            = Article With Tags
            @CherOliv
            2022-06-10
            :jbake-title: Article With Tags
            :jbake-tags: blog, kotlin, test
            :jbake-type: post
            :jbake-status: published
            :jbake-date: 2022-06-10
            :summary: A tagged article

            Body.
            """.trimIndent()

        val article = parser.parse(adoc)
        val rendered = renderer.render(article)

        assertTrue(
            rendered.contains(":jbake-tags: blog, kotlin, test"),
            "Expected jbake-tags preserved, got: ${rendered.take(300)}",
        )
        assertTrue(
            rendered.contains(":summary: A tagged article"),
            "Expected summary preserved, got: ${rendered.take(300)}",
        )
    }

    @Test
    fun `renders translated title in jbake native header`() {
        val article =
            PivotArticle(
                frontmatter =
                    PivotFrontmatter(
                        title = "Translated Title",
                        date = "2020-01-15",
                        type = "post",
                        status = "published",
                        author = "CherOliv",
                        jbakeAttributes =
                            mapOf(
                                "title" to "Original Title",
                                "type" to "post",
                                "status" to "published",
                                "date" to "2020-01-15",
                                "tags" to "blog",
                                "summary" to "Original summary",
                            ),
                    ),
                blocks = listOf(PivotBlock.Paragraph(listOf(PivotInline.Text("Translated body.", true)))),
            )

        val rendered = renderer.render(article)

        assertTrue(
            rendered.contains("= Translated Title"),
            "Expected translated document title, got: ${rendered.take(80)}",
        )
        assertTrue(
            rendered.contains("@CherOliv"),
            "Expected author preserved, got: ${rendered.take(100)}",
        )
        assertTrue(
            rendered.contains(":jbake-title: Translated Title"),
            "Expected jbake-title translated, got: ${rendered.take(200)}",
        )
        assertTrue(
            rendered.contains("Translated body."),
            "Expected translated body, got: ${rendered.take(300)}",
        )
        assertTrue(
            rendered.contains(":jbake-tags: blog"),
            "Expected tags preserved, got: ${rendered.take(300)}",
        )
    }

    @Test
    fun `renders paragraph with LineBreak as plus continuation lines`() {
        val article =
            PivotArticle(
                frontmatter =
                    PivotFrontmatter(
                        title = "LineBreak Test",
                        date = "2020-01-15",
                        type = "post",
                        status = "published",
                        author = "CherOliv",
                        jbakeAttributes =
                            mapOf(
                                "title" to "LineBreak Test",
                                "type" to "post",
                                "status" to "published",
                                "date" to "2020-01-15",
                            ),
                    ),
                blocks =
                    listOf(
                        PivotBlock.Paragraph(
                            listOf(
                                PivotInline.Text("depuis le dossier ou est le fichier", true),
                                PivotInline.LineBreak,
                                PivotInline.Text("ouvrir un terminal et copier coller", true),
                                PivotInline.LineBreak,
                                PivotInline.Text("resultat attendu.", true),
                            ),
                        ),
                    ),
            )

        val rendered = renderer.render(article)

        assertTrue(
            rendered.contains("depuis le dossier ou est le fichier +"),
            "Expected first line with + continuation, got: ${rendered.take(300)}",
        )
        assertTrue(
            rendered.contains("ouvrir un terminal et copier coller +"),
            "Expected second line with + continuation, got: ${rendered.take(300)}",
        )
        assertTrue(
            rendered.contains("resultat attendu."),
            "Expected last line without +, got: ${rendered.take(300)}",
        )
    }

    @Test
    fun `jbake native roundtrip preserves plus line continuations`() {
        val adoc =
            """
            = Continuation Test
            @CherOliv
            2020-01-15
            :jbake-type: post
            :jbake-status: published
            :jbake-date: 2020-01-15

            depuis le dossier ou est le fichier +
            ouvrir un terminal et copier coller +
            resultat attendu.
            """.trimIndent()

        val article = parser.parse(adoc)
        val rendered = renderer.render(article)

        assertTrue(
            rendered.contains("depuis le dossier ou est le fichier +"),
            "Roundtrip should preserve + continuation on first line",
        )
        assertTrue(
            rendered.contains("ouvrir un terminal et copier coller +"),
            "Roundtrip should preserve + continuation on second line",
        )
        assertTrue(
            rendered.contains("resultat attendu."),
            "Roundtrip should preserve last line without +",
        )
    }

    @Test
    fun `jbake native roundtrip preserves description list`() {
        val adoc =
            """
            = DL Test
            @CherOliv
            2020-01-15
            :jbake-type: post
            :jbake-status: published
            :jbake-date: 2020-01-15

            https://a.com[label]:: First definition.
            https://b.com[label]:: Second definition.
            """.trimIndent()

        val article = parser.parse(adoc)
        val rendered = renderer.render(article)
        val reparsed = parser.parse(rendered)

        assertEquals(article.blocks.size, reparsed.blocks.size)
        assertTrue(reparsed.blocks[0] is PivotBlock.DescriptionList)
    }

    @Test
    fun `jbake native roundtrip preserves block macro`() {
        val adoc =
            """
            = Macro Test
            @CherOliv
            2020-01-15
            :jbake-type: post
            :jbake-status: published
            :jbake-date: 2020-01-15

            image::diagram.png[Architecture]
            """.trimIndent()

        val article = parser.parse(adoc)
        val rendered = renderer.render(article)
        val reparsed = parser.parse(rendered)

        assertEquals(article.blocks.size, reparsed.blocks.size)
        assertTrue(reparsed.blocks[0] is PivotBlock.BlockMacro)
    }

    @Test
    fun `jbake native description list renders each item on its own line`() {
        val adoc =
            """
            = DL Test
            @CherOliv
            2020-01-15
            :jbake-type: post
            :jbake-status: published
            :jbake-date: 2020-01-15

            term1:: def1
            term2:: def2
            term3:: def3
            """.trimIndent()

        val article = parser.parse(adoc)
        val rendered = renderer.render(article)
        val lines = rendered.lines().filter { it.contains("::") }
        assertEquals(3, lines.size, "Each description list item should be on its own line")
    }
}
