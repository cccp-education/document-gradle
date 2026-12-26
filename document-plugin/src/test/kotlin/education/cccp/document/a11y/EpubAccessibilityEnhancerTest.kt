// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.a11y

import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DOC-A11Y / GBL-011-3 — the deterministic EPUB post-processing.
 *
 * The enhancer adds the producer guarantees the EPUB3 backend does not emit
 * (empty `alt` on images without alt, OPF accessibility metadata) and stays
 * idempotent: a compliant archive is never rewritten.
 */
class EpubAccessibilityEnhancerTest {
    @TempDir
    lateinit var dir: File

    private fun epub(
        xhtml: String = """<html><body><h1>T</h1><img src="a.png"/></body></html>""",
        opf: String = """<package><metadata><dc:language>fr</dc:language></metadata></package>""",
        name: String = "book.epub",
    ): File {
        val file = File(dir, name)
        ZipOutputStream(file.outputStream()).use { zip ->
            fun write(
                entryName: String,
                content: String,
                method: Int = ZipEntry.DEFLATED,
            ) {
                val entry = ZipEntry(entryName)
                entry.method = method
                if (method == ZipEntry.STORED) {
                    val bytes = content.toByteArray()
                    val crc = java.util.zip.CRC32()
                    crc.update(bytes)
                    entry.size = bytes.size.toLong()
                    entry.crc = crc.value
                }
                zip.putNextEntry(entry)
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
            write("mimetype", "application/epub+zip", ZipEntry.STORED)
            write("META-INF/container.xml", "<container/>")
            write("EPUB/content.opf", opf)
            write("EPUB/chapter.xhtml", xhtml)
        }
        return file
    }

    private fun read(
        file: File,
        entryName: String,
    ): String =
        ZipFile(file).use { zip ->
            zip.getInputStream(zip.getEntry(entryName)).bufferedReader().readText()
        }

    @Test
    fun `enhance adds lang alt and OPF accessibility metadata`() {
        val file = epub()

        val outcome = EpubAccessibilityEnhancer.enhance(file, "fr")

        assertTrue(outcome.changed)
        assertTrue(outcome.changedEntries.contains("EPUB/chapter.xhtml"))
        assertTrue(outcome.changedEntries.contains("EPUB/content.opf"))
        val xhtml = read(file, "EPUB/chapter.xhtml")
        assertTrue(xhtml.contains("lang=\"fr\""))
        assertTrue(xhtml.contains("alt=\"\""))
        assertTrue(read(file, "EPUB/content.opf").contains("schema:accessMode"))
    }

    @Test
    fun `enhance keeps the mimetype entry first and stored`() {
        val file = epub()

        EpubAccessibilityEnhancer.enhance(file, "fr")

        ZipFile(file).use { zip ->
            val entries = zip.entries().asSequence().toList()
            assertEquals("mimetype", entries.first().name)
            assertEquals(ZipEntry.STORED, entries.first().method)
        }
    }

    @Test
    fun `enhance does not rewrite a compliant EPUB`() {
        val compliant =
            epub(
                xhtml = """<html lang="fr" xml:lang="fr"><body><h1>T</h1><img src="a.png" alt="page"/></body></html>""",
                opf = """<package><metadata><meta property="schema:accessMode">textual</meta></metadata></package>""",
                name = "compliant.epub",
            )
        val before = compliant.readBytes()

        val outcome = EpubAccessibilityEnhancer.enhance(compliant, "fr")

        assertFalse(outcome.changed)
        assertTrue(before.contentEquals(compliant.readBytes()))
    }

    @Test
    fun `enhance is idempotent`() {
        val file = epub()
        EpubAccessibilityEnhancer.enhance(file, "fr")

        val second = EpubAccessibilityEnhancer.enhance(file, "fr")

        assertFalse(second.changed)
    }

    @Test
    fun `enhance preserves an existing alt attribute`() {
        val file = epub(xhtml = """<html lang="fr"><body><img src="a.png" alt="page 12"/></body></html>""")

        EpubAccessibilityEnhancer.enhance(file, "fr")

        assertTrue(read(file, "EPUB/chapter.xhtml").contains("alt=\"page 12\""))
    }
}
