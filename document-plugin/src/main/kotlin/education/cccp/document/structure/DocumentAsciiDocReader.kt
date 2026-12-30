// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.structure

import asciidoc.kernel.AsciiDocCapability
import asciidoc.kernel.AsciiDocEngine
import asciidoc.kernel.AsciiDocEngineException
import asciidoc.kernel.AsciiDocReadOptions
import asciidoc.kernel.AsciiDocResult
import asciidoc.kernel.AsciiDocSource
import asciidoc.kernel.engine.AsciidocKmpEngine
import asciidoc.kernel.engine.AsciidoctorJEngine
import org.asciidoctor.Asciidoctor

/**
 * Document-side port over the N1 `asciidoc-kernel` reader (GBL-016 US-6).
 *
 * The port re-exposes the neutral contract without leaking engine types into
 * callers; the renderer remains AsciidoctorJ and is not part of this seam.
 */
internal fun interface DocumentAsciiDocReader {
    fun read(
        source: AsciiDocSource,
        options: AsciiDocReadOptions,
    ): AsciiDocResult
}

/** Adapter from an N1 [AsciiDocEngine] to the document reader port. */
internal class KernelDocumentAsciiDocReader(
    private val engine: AsciiDocEngine,
) : DocumentAsciiDocReader {
    val engineId: String get() = engine.id

    override fun read(
        source: AsciiDocSource,
        options: AsciiDocReadOptions,
    ): AsciiDocResult = engine.read(source, options)
}

/**
 * Registration and explicit selection of the N1 reader engines.
 *
 * `asciidoctorj` is the reference engine and the default; `asciidoc-kmp` is
 * the opt-in engine. An unknown id is rejected by the N1 contract, never
 * silently degraded to the default.
 */
internal object DocumentAsciiDocReaders {
    const val DEFAULT_ENGINE_ID: String = "asciidoctorj"
    const val KMP_ENGINE_ID: String = "asciidoc-kmp"

    fun availableEngineIds(): Set<String> = setOf(DEFAULT_ENGINE_ID, KMP_ENGINE_ID)

    fun canonical(engineId: String?): String =
        when (val id = engineId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }) {
            null -> DEFAULT_ENGINE_ID
            "kmp", "asciidoc-kmp", "asciidoc.kmp" -> KMP_ENGINE_ID
            "asciidoctorj", "asciidoctor-j", "default" -> DEFAULT_ENGINE_ID
            else -> id
        }

    fun create(
        engineId: String?,
        asciidoctor: Asciidoctor? = null,
    ): DocumentAsciiDocReader {
        val selected = canonical(engineId)
        val engine: AsciiDocEngine =
            when (selected) {
                DEFAULT_ENGINE_ID -> AsciidoctorJEngine(asciidoctor ?: Asciidoctor.Factory.create())
                KMP_ENGINE_ID -> AsciidocKmpEngine()
                else ->
                    throw AsciiDocEngineException(
                        "unknown AsciiDoc engine '$selected' " +
                            "(available: ${availableEngineIds().sorted()})",
                    )
            }
        if (!engine.supports(AsciiDocCapability.READER)) {
            throw AsciiDocEngineException("engine '${engine.id}' does not support READER")
        }
        return KernelDocumentAsciiDocReader(engine)
    }
}
