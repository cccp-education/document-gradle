// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Publication guard for issue #5 (rollout): `document-plugin` published the
 * workspace BOM platform (its `kotlin-stdlib 2.5.0` constraint) and the
 * transitive `kotlin-stdlib` of `plantuml-plugin`. The BOM is build-time only,
 * the stdlib is compileOnly, and the plantuml stdlib transitive is excluded.
 */
class PublishedKotlinStdBoundaryTest {
    private val build = File(System.getProperty("user.dir")).resolve("build.gradle.kts").readText()

    @Test
    fun `the workspace BOM is build-time only, never published`() {
        assertTrue(build.contains("compileOnly(platform("), "the workspace BOM must stay compileOnly (issue #5)")
        assertFalse(build.contains("implementation(platform("), "publishing the BOM leaks its kotlin-stdlib constraint")
    }

    @Test
    fun `plantuml-plugin does not drag a Kotlin stdlib into consumers`() {
        assertTrue(
            build.contains("exclude(group = \"org.jetbrains.kotlin\", module = \"kotlin-stdlib\")"),
            "plantuml-plugin's kotlin-stdlib transitive must be excluded (issue #5)",
        )
    }
}
