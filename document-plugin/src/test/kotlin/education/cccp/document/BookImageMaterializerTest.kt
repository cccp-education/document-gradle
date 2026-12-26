// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class BookImageMaterializerTest {
    @TempDir
    lateinit var workDir: File

    private fun scan(name: String): File {
        val directory = File(workDir, "scans").apply { mkdirs() }
        return directory.resolve(name).apply { writeBytes(byteArrayOf(1, 2, 3)) }
    }

    @Test
    fun `resolveTargets keeps only referenced scans that exist`() {
        val imageDir = File(workDir, "scans").apply { mkdirs() }
        File(imageDir, "001.jpg").writeBytes(byteArrayOf(1))
        val content = "= Book\n\nimage::001.jpg[]\n\nimage::ghost.jpg[]\n"

        val targets = BookImageMaterializer.resolveTargets(content, imageDir)

        assertEquals(setOf("001.jpg"), targets.keys)
    }

    @Test
    fun `materialise copies referenced scans into the images directory`() {
        val source = scan("001.jpg")
        val outputDir = File(workDir, "output")

        BookImageMaterializer.materialise(mapOf("001.jpg" to source), outputDir)

        val copied = File(outputDir, "${BookImageMaterializer.IMAGES_DIR}/001.jpg")
        assertTrue(copied.isFile)
        assertTrue(copied.readBytes().contentEquals(source.readBytes()))
    }

    @Test
    fun `materialise is a no-op when no scan is referenced`() {
        val outputDir = File(workDir, "output-empty")

        BookImageMaterializer.materialise(emptyMap(), outputDir)

        assertFalse(File(outputDir, BookImageMaterializer.IMAGES_DIR).exists())
    }

    @Test
    fun `materialise skips a missing source file`() {
        val outputDir = File(workDir, "output-missing")

        BookImageMaterializer.materialise(mapOf("ghost.jpg" to File(workDir, "ghost.jpg")), outputDir)

        assertFalse(File(outputDir, "${BookImageMaterializer.IMAGES_DIR}/ghost.jpg").exists())
    }
}
