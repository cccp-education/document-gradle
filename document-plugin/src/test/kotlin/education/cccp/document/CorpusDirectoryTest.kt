// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** DOC-PRO-SECURITY — the corpus directory is resolved without a hardcoded path. */
class CorpusDirectoryTest {
    @TempDir
    lateinit var dir: File

    @AfterEach
    fun clearProperty() {
        System.clearProperty("document.corpus.dir")
    }

    @Test
    fun `the system property overrides the default resolution`() {
        System.setProperty("document.corpus.dir", dir.absolutePath)

        assertEquals(dir, CorpusDirectory.resolve())
    }

    @Test
    fun `an unset property falls back to the workspace-relative corpus path`() {
        System.clearProperty("document.corpus.dir")

        assertTrue(CorpusDirectory.resolve().path.endsWith("office/metiers/FPA"))
    }
}
