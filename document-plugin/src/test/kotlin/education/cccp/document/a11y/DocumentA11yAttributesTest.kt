// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.a11y

import kotlin.test.Test
import kotlin.test.assertEquals

/** DOC-A11Y / GBL-011-3 — the language-driven AsciidoctorJ attributes. */
class DocumentA11yAttributesTest {
    @Test
    fun `blank language falls back to the default`() {
        assertEquals(mapOf("lang" to "fr"), DocumentA11yAttributes.forLanguage(null))
        assertEquals(mapOf("lang" to "fr"), DocumentA11yAttributes.forLanguage("  "))
    }

    @Test
    fun `the language is normalized and injected as lang`() {
        assertEquals(mapOf("lang" to "en"), DocumentA11yAttributes.forLanguage(" en "))
        assertEquals("de", DocumentA11yAttributes.normalize("de"))
    }
}
