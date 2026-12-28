// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.a11y

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * DOC-A11Y / GBL-011-3 — deterministic post-processing of the produced EPUB.
 *
 * The AsciidoctorJ EPUB3 backend already emits `lang`, `epub:type` and the
 * landmarks navigation from the `:lang:` attribute injected by the converter.
 * Two producer guarantees remain its responsibility:
 *
 * - every `<img>` carries an `alt` attribute (`alt=""` declares a decorative
 *   image; an absent attribute is an error for a screen reader);
 * - the OPF declares the EPUB 3 accessibility metadata (`schema:accessMode`,
 *   `schema:accessibilityFeature`, `schema:accessibilityHazard`).
 *
 * The operation is **idempotent** (Ink Economy Law): a compliant EPUB is never
 * rewritten, and a rewritten EPUB carries no duplicate metadata. The zip layout
 * is preserved (`mimetype` first, stored uncompressed — EPUB container rule).
 */
public object EpubAccessibilityEnhancer {
    /** The outcome of one enhancement pass. */
    public data class Outcome(
        val changed: Boolean,
        val changedEntries: List<String> = emptyList(),
    )

    private val HTML_TAG = Regex("<html\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val LANG_ATTRIBUTE = Regex("(^|\\s)(xml:)?lang\\s*=", RegexOption.IGNORE_CASE)
    private val IMG_TAG = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val ALT_ATTRIBUTE = Regex("\\salt\\s*=", RegexOption.IGNORE_CASE)
    private val METADATA_CLOSE = Regex("</metadata\\s*>", RegexOption.IGNORE_CASE)
    private val ACCESS_MODE_MARKER = "schema:accessMode"

    private val ACCESSIBILITY_METADATA: List<String> =
        listOf(
            """<meta property="schema:accessMode">textual</meta>""",
            """<meta property="schema:accessModeSufficient">textual</meta>""",
            """<meta property="schema:accessibilityFeature">tableOfContents</meta>""",
            """<meta property="schema:accessibilityFeature">structuralNavigation</meta>""",
            """<meta property="schema:accessibilityHazard">none</meta>""",
        )

    private data class ZipContent(
        val name: String,
        val time: Long,
        val content: ByteArray,
    )

    /**
     * Enhances [epub] in place for the document [language].
     *
     * @return whether the file changed and which entries were rewritten
     */
    public fun enhance(
        epub: File,
        language: String? = null,
    ): Outcome {
        if (!epub.isFile) return Outcome(changed = false)
        val lang = DocumentA11yAttributes.normalize(language)
        val entries = readEntries(epub)
        val changedEntries = mutableListOf<String>()
        val enhanced =
            entries.map { entry ->
                val transformed =
                    when {
                        entry.name.endsWith(".xhtml", ignoreCase = true) ||
                            entry.name.endsWith(".html", ignoreCase = true) -> enhanceXhtml(entry.content, lang)
                        entry.name.endsWith(".opf", ignoreCase = true) -> enhanceOpf(entry.content)
                        else -> entry.content
                    }
                if (!transformed.contentEquals(entry.content)) changedEntries += entry.name
                entry.copy(content = transformed)
            }
        if (changedEntries.isEmpty()) return Outcome(changed = false)
        rewrite(epub, enhanced)
        return Outcome(changed = true, changedEntries = changedEntries)
    }

    private fun readEntries(epub: File): List<ZipContent> =
        ZipFile(epub).use { zip ->
            zip
                .entries()
                .asSequence()
                .map { entry ->
                    ZipContent(
                        name = entry.name,
                        time = entry.time,
                        content = if (entry.isDirectory) ByteArray(0) else zip.getInputStream(entry).use { it.readBytes() },
                    )
                }.toList()
        }

    private fun enhanceXhtml(
        content: ByteArray,
        lang: String,
    ): ByteArray {
        val original = content.toString(Charsets.UTF_8)
        var text = original

        val htmlTag = HTML_TAG.find(text)
        if (htmlTag != null && !LANG_ATTRIBUTE.containsMatchIn(htmlTag.value)) {
            val closing = closingOf(htmlTag.value)
            val body = htmlTag.value.removeSuffix(closing)
            val replacement = "$body lang=\"$lang\" xml:lang=\"$lang\"$closing"
            text = text.replaceRange(htmlTag.range, replacement)
        }

        text =
            IMG_TAG.replace(text) { match ->
                if (ALT_ATTRIBUTE.containsMatchIn(match.value)) {
                    match.value
                } else {
                    val closing = closingOf(match.value)
                    match.value.removeSuffix(closing) + " alt=\"\"$closing"
                }
            }

        return if (text == original) content else text.toByteArray(Charsets.UTF_8)
    }

    private fun closingOf(tag: String): String = if (tag.endsWith("/>")) "/>" else ">"

    private fun enhanceOpf(content: ByteArray): ByteArray {
        val original = content.toString(Charsets.UTF_8)
        if (original.contains(ACCESS_MODE_MARKER)) return content
        val close = METADATA_CLOSE.find(original) ?: return content
        val prefix = original.substring(0, close.range.first)
        val separator = if (prefix.endsWith("\n")) "" else "\n"
        val insertion = separator + ACCESSIBILITY_METADATA.joinToString("") { "    $it\n" }
        val text = prefix + insertion + original.substring(close.range.first)
        return text.toByteArray(Charsets.UTF_8)
    }

    private fun rewrite(
        epub: File,
        entries: List<ZipContent>,
    ) {
        val temp = File(epub.parentFile, epub.name + ".a11y.tmp")
        val ordered = entries.sortedBy { if (it.name == "mimetype") 0 else 1 }
        try {
            ZipOutputStream(temp.outputStream().buffered()).use { zip ->
                ordered.forEach { entry ->
                    val zipEntry = ZipEntry(entry.name)
                    if (entry.time > 0) zipEntry.time = entry.time
                    if (entry.name == "mimetype") {
                        zipEntry.method = ZipEntry.STORED
                        zipEntry.size = entry.content.size.toLong()
                        zipEntry.crc = CRC32().apply { update(entry.content) }.value
                    }
                    zip.putNextEntry(zipEntry)
                    if (entry.content.isNotEmpty()) zip.write(entry.content)
                    zip.closeEntry()
                }
            }
            Files.move(temp.toPath(), epub.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            if (temp.exists()) temp.delete()
        }
    }
}
