// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import java.io.File

/**
 * Resolves the optional private content corpus (office/metiers/FPA) without
 * hardcoding a developer path.
 *
 * Resolution order: system property `document.corpus.dir` (forwarded from the
 * Gradle property `-Pdocument.corpus.dir`), environment variable
 * `DOCUMENT_CORPUS_DIR`, then the nearest `office/metiers/FPA` walking up from
 * the working directory (workspace dogfooding). On a public checkout with no
 * corpus, the returned path does not exist and the corpus tests self-skip.
 */
object CorpusDirectory {
    private const val RELATIVE = "office/metiers/FPA"

    fun resolve(): File {
        val configured =
            System.getProperty("document.corpus.dir")?.trim()?.takeIf { it.isNotEmpty() }
                ?: System.getenv("DOCUMENT_CORPUS_DIR")?.trim()?.takeIf { it.isNotEmpty() }
        if (configured != null) return File(configured)
        val start = File("").absoluteFile
        return generateSequence(start) { it.parentFile }
            .map { File(it, RELATIVE) }
            .firstOrNull { it.isDirectory }
            ?: File(start, RELATIVE)
    }
}
