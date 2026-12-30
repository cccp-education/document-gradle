// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.asciidoctor.Asciidoctor
import org.asciidoctor.Options
import org.asciidoctor.ast.Document
import java.io.File

/**
 * Owns one AsciidoctorJ instance created lazily from [factory] (DOC-PRO-ARCH P1-3).
 *
 * Creating an [Asciidoctor] instance starts the JRuby runtime; recreating it on
 * every conversion (5 formats of the bookPipeline = 5 JRuby startups) is
 * expensive. The instance is created on first use, shared across conversions,
 * and shut down by [close] when its owner ends (Gradle build lifecycle via
 * [AsciidoctorBuildService]).
 *
 * The factory is a constructor parameter (test seam): tests inject a counting
 * factory to prove reuse without any mutable global state.
 */
public class AsciidoctorRuntime(
    private val factory: () -> Asciidoctor = { Asciidoctor.Factory.create() },
) : AsciidoctorOperations,
    AutoCloseable {
    private val lock = Any()

    @Volatile
    private var instance: Asciidoctor? = null

    private fun current(): Asciidoctor = instance ?: factory().also { instance = it }

    internal fun asciidoctor(): Asciidoctor = synchronized(lock) { current() }

    override fun convertFile(
        source: File,
        options: Options,
    ): String? =
        synchronized(lock) {
            current().convertFile(source, options)
        }

    override fun load(
        source: File,
        options: Options,
    ): Document =
        synchronized(lock) {
            current().loadFile(source, options)
        }

    /**
     * Shuts the owned AsciidoctorJ instance down and releases the reference.
     * Best-effort: a shutdown failure must never mask the build result.
     */
    override fun close() {
        synchronized(lock) {
            val running = instance ?: return
            instance = null
            try {
                running.shutdown()
            } catch (_: RuntimeException) {
                // best-effort shutdown — the instance is already detached
            }
        }
    }
}
