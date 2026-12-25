// SPDX-License-Identifier: Apache-2.0
package document

import org.asciidoctor.Asciidoctor
import org.asciidoctor.Options
import org.asciidoctor.ast.Document
import java.io.File

/**
 * Shares a single [Asciidoctor] instance across all conversions (DOC-CR3-1).
 *
 * Creating an [Asciidoctor] instance starts the JRuby runtime; recreating it
 * on every conversion (5 formats of the bookPipeline = 5 JRuby startups) is
 * expensive. The instance is created lazily on first call and reused for all
 * subsequent conversions. Access is synchronized because the [Asciidoctor]
 * instance is not guaranteed to be thread-safe.
 *
 * Test point: [setProviderForTest] injects a counting provider to verify reuse
 * (baby-step TDD, [AsciidoctorHolderTest]).
 */
internal object AsciidoctorHolder {
    @Volatile
    private var instance: Asciidoctor? = null

    @Volatile
    private var provider: () -> Asciidoctor = { Asciidoctor.Factory.create() }

    private val lock = Any()

    internal fun setProviderForTest(testProvider: () -> Asciidoctor) {
        provider = testProvider
        instance = null
    }

    internal fun resetProvider() {
        provider = { Asciidoctor.Factory.create() }
        instance = null
    }

    fun convertFile(
        source: File,
        options: Options,
    ): String? =
        synchronized(lock) {
            val asciidoctor = instance ?: provider().also { instance = it }
            asciidoctor.convertFile(source, options)
        }

    /**
     * Loads the AsciidoctorJ object model (AST) of [source] with the same shared
     * instance (DOC-SEMANTIC-TABLE, decision D6/D11).
     *
     * Parallel to [convertFile] : the JRuby runtime is started once and reused.
     * The caller passes the same [Options]/`SafeMode` as the conversion, so a
     * non-trusted document (OCR/LLM) cannot trigger filesystem access through
     * macros during the lifting.
     */
    fun load(
        source: File,
        options: Options,
    ): Document =
        synchronized(lock) {
            val asciidoctor = instance ?: provider().also { instance = it }
            asciidoctor.loadFile(source, options)
        }
}
