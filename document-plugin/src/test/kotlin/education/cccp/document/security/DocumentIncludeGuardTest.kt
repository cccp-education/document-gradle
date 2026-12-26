// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.security

import org.gradle.api.GradleException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.nio.file.Files

class DocumentIncludeGuardTest {
    private val baseDir = Files.createTempDirectory("include-guard").toFile()
    private val escaping = "= Title\n\ninclude::../secret.adoc[]\n"

    @Test
    fun `OFF mode skips the audit even on a forbidden include`() {
        DocumentIncludeGuard.check(escaping, baseDir, IncludeGuardMode.OFF) { error("must not warn") }
    }

    @Test
    fun `STRICT mode rejects a forbidden include before conversion`() {
        val failure =
            assertThrows(GradleException::class.java) {
                DocumentIncludeGuard.check(escaping, baseDir, IncludeGuardMode.STRICT)
            }

        assertEquals(true, failure.message.orEmpty().contains("Include guard (STRICT)"))
    }

    @Test
    fun `LENIENT mode reports a forbidden include without failing`() {
        val warnings = mutableListOf<String>()

        DocumentIncludeGuard.check(escaping, baseDir, IncludeGuardMode.LENIENT) { warnings += it }

        assertEquals(1, warnings.size)
        assertEquals(true, warnings.single().contains("Include guard (LENIENT)"))
    }

    @Test
    fun `valid include produces no warning and no failure`() {
        val warnings = mutableListOf<String>()
        val content = "= Title\n\ninclude::chapter.adoc[]\n"

        DocumentIncludeGuard.check(content, baseDir, IncludeGuardMode.STRICT) { warnings += it }

        assertEquals(emptyList<String>(), warnings)
    }
}
