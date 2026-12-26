// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.asciidoctor.Asciidoctor
import org.asciidoctor.SafeMode
import org.asciidoctor.ast.Document
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.nio.file.Files

/**
 * DOC-PRO-ARCH P1-3 — the AsciidoctorJ runtime is created once per owner and
 * reused across conversions, and its lifecycle ends with [AsciidoctorRuntime.close].
 *
 * The factory is injected through the constructor (no mutable global provider),
 * so the reuse proof is a plain unit test.
 */
class AsciidoctorRuntimeTest {
    private fun source(): DocumentSource {
        val dir = Files.createTempDirectory("asciidoctor-runtime").toFile()
        val file = File(dir, "src.adoc").apply { writeText("= Title\n\n== Section\n\nText.") }
        return DocumentSource(file)
    }

    @Test
    fun `reuses the same AsciidoctorJ instance across conversions`() {
        var createCount = 0
        val runtime =
            AsciidoctorRuntime {
                createCount++
                Asciidoctor.Factory.create()
            }
        try {
            val source = source()
            DocumentConverter.convertToHtml(source, DocumentTheme(), SafeMode.SAFE, "en", runtime)
            DocumentConverter.convertToHtml(source, DocumentTheme(), SafeMode.SAFE, "en", runtime)

            assertEquals(
                1,
                createCount,
                "the AsciidoctorJ instance must be created once and reused across conversions",
            )
        } finally {
            runtime.close()
        }
    }

    @Test
    fun `close shuts the instance down and a later use creates a fresh one`() {
        var createCount = 0
        val fake = FakeAsciidoctor()
        val runtime =
            AsciidoctorRuntime {
                createCount++
                Proxy.newProxyInstance(Asciidoctor::class.java.classLoader, arrayOf(Asciidoctor::class.java), fake) as Asciidoctor
            }
        val source = source()

        DocumentConverter.convertToHtml(source, DocumentTheme(), SafeMode.SAFE, "en", runtime)
        DocumentConverter.convertToHtml(source, DocumentTheme(), SafeMode.SAFE, "en", runtime)
        assertEquals(1, createCount)
        assertEquals(2, fake.conversions)
        assertEquals(0, fake.shutdowns)

        runtime.close()
        assertEquals(1, fake.shutdowns, "close must shut the owned AsciidoctorJ instance down")

        DocumentConverter.convertToHtml(source, DocumentTheme(), SafeMode.SAFE, "en", runtime)
        assertEquals(2, createCount, "a conversion after close must create a fresh instance")
        assertEquals(3, fake.conversions)
    }

    @Test
    fun `build service delegates to its runtime and closes it`() {
        var createCount = 0
        val fake = FakeAsciidoctor()
        val runtime =
            AsciidoctorRuntime {
                createCount++
                Proxy.newProxyInstance(Asciidoctor::class.java.classLoader, arrayOf(Asciidoctor::class.java), fake) as Asciidoctor
            }
        val service = ConcreteAsciidoctorBuildService(runtime)
        val source = source()

        DocumentConverter.convertToHtml(source, DocumentTheme(), SafeMode.SAFE, "en", service)
        DocumentConverter.convertToHtml(source, DocumentTheme(), SafeMode.SAFE, "en", service)
        assertEquals(1, createCount, "the build service must reuse its runtime")
        assertEquals(2, fake.conversions)

        service.close()
        assertEquals(1, fake.shutdowns, "closing the build service must close its runtime")
    }

    private class ConcreteAsciidoctorBuildService(
        private val runtime: AsciidoctorRuntime,
    ) : AsciidoctorBuildService() {
        override fun getParameters(): AsciidoctorBuildService.Params = object : AsciidoctorBuildService.Params {}

        override fun createRuntime(): AsciidoctorRuntime = runtime
    }

    private class FakeAsciidoctor : InvocationHandler {
        var conversions = 0
        var shutdowns = 0

        override fun invoke(
            proxy: Any,
            method: Method,
            args: Array<out Any>?,
        ): Any? =
            when (method.name) {
                "convertFile" -> {
                    conversions++
                    "<html/>"
                }
                "shutdown" -> {
                    shutdowns++
                    null
                }
                "loadFile" -> null as Document?
                "toString" -> "FakeAsciidoctor"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                else -> null
            }
    }
}
