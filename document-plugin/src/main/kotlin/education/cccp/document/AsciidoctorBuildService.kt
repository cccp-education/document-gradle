// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.asciidoctor.Options
import org.asciidoctor.ast.Document
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import java.io.File

/**
 * Gradle [BuildService] owning the AsciidoctorJ runtime of one build
 * (DOC-PRO-ARCH P1-3).
 *
 * Replaces the daemon-wide `AsciidoctorHolder` singleton: the service is
 * instantiated once per build by Gradle, shared by every task declaring
 * `usesService` (conversions, AST lifting), and closed by Gradle at the end of
 * the build (the runtime shuts its JRuby instance down). No state survives in
 * the Gradle daemon between builds and there is no mutable test provider in
 * production code — test injection happens through the constructor of
 * [AsciidoctorRuntime].
 *
 * Concurrency is serialized by the registration ([registerAsciidoctorService]
 * sets `maxParallelUsages` to 1) because a JRuby AsciidoctorJ instance is not
 * safe to share across concurrent threads.
 */
public abstract class AsciidoctorBuildService :
    BuildService<AsciidoctorBuildService.Params>,
    AsciidoctorOperations,
    AutoCloseable {
    /** Marker parameters — the runtime lives in the service instance. */
    public interface Params : BuildServiceParameters

    private val lock = Any()

    @Volatile
    private var runtime: AsciidoctorRuntime? = null

    /** Test seam: subclasses may supply a runtime built with a fake factory. */
    internal open fun createRuntime(): AsciidoctorRuntime = AsciidoctorRuntime()

    private fun runtime(): AsciidoctorRuntime =
        runtime ?: synchronized(lock) {
            runtime ?: createRuntime().also { runtime = it }
        }

    override fun convertFile(
        source: File,
        options: Options,
    ): String? = runtime().convertFile(source, options)

    override fun load(
        source: File,
        options: Options,
    ): Document = runtime().load(source, options)

    internal fun asciidoctor(): org.asciidoctor.Asciidoctor = runtime().asciidoctor()

    override fun close() {
        synchronized(lock) {
            runtime?.close()
            runtime = null
        }
    }

    public companion object {
        /** Canonical shared-services name of the document Asciidoctor runtime. */
        public const val SERVICE_NAME: String = "documentAsciidoctor"
    }
}
