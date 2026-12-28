// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PivotYamlParserTest {
    @Test
    fun `parse tolerates a malformed attribute line without a colon`() {
        val yaml =
            """
            article:
              frontmatter:
                title: "Title"
                jbake_attributes:
                  "broken"
                asciidoc_attributes:
                  "k": "v"
              blocks:
            """.trimIndent()

        val article = PivotYamlParser().parse(yaml)

        assertEquals("Title", article.frontmatter.title)
        assertTrue(article.frontmatter.jbakeAttributes.isEmpty())
        assertEquals("v", article.frontmatter.asciidocAttributes["k"])
    }

    @Test
    fun `parse keeps quoted jbake and asciidoc attributes`() {
        val yaml =
            """
            article:
              frontmatter:
                title: "T"
                jbake_attributes:
                  "jbake.tags": "a,b"
                asciidoc_attributes:
                  "lang": "en"
              blocks:
            """.trimIndent()

        val article = PivotYamlParser().parse(yaml)

        assertEquals("a,b", article.frontmatter.jbakeAttributes["jbake.tags"])
        assertEquals("en", article.frontmatter.asciidocAttributes["lang"])
    }
}
