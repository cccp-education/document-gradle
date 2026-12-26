// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.ci

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.test.assertTrue

/**
 * DOC-PRO-CI (P2-2) — guard on the lightweight pull-request gate.
 *
 * The full validation (`test.yml`) stays manual (`workflow_dispatch`/tag); the
 * PR gate is the documented OSS exception: it runs static + unit + functional
 * on `pull_request`, ignores documentation-only paths, and publishes reports.
 */
class PrGateWorkflowTest {
    private fun repositoryRoot(): File =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, ".github/workflows/test.yml").exists() }
            ?: File("..").absoluteFile

    private val prGate: File get() = File(repositoryRoot(), ".github/workflows/pr-gate.yml")
    private val fullWorkflow: File get() = File(repositoryRoot(), ".github/workflows/test.yml")

    @Test
    fun `pr gate runs static unit and functional on pull_request ignoring docs`() {
        assumeTrue(prGate.exists(), "pr-gate.yml not found at ${prGate.absolutePath}")

        val workflow = prGate.readText()
        assertTrue(workflow.contains("pull_request:"), "PR gate must trigger on pull_request")
        assertTrue(workflow.contains("paths-ignore:"), "PR gate must ignore documentation-only paths")
        assertTrue(workflow.contains("'**/*.adoc'"), "PR gate must ignore .adoc files")
        assertTrue(workflow.contains("static:"), "PR gate must run the static job")
        assertTrue(workflow.contains("unit:"), "PR gate must run the unit job")
        assertTrue(workflow.contains("functional:"), "PR gate must run the functional shards")
        assertTrue(workflow.contains("ci/run.sh fast"), "PR static gate must use ci/run.sh fast")
        assertTrue(workflow.contains("ci/run.sh test"), "PR unit gate must use ci/run.sh test")
        assertTrue(workflow.contains("upload-artifact"), "PR gate must publish test reports")
    }

    @Test
    fun `full validation workflow stays manual`() {
        assumeTrue(fullWorkflow.exists(), "test.yml not found at ${fullWorkflow.absolutePath}")

        val workflow = fullWorkflow.readText()
        assertTrue(workflow.contains("workflow_dispatch:"), "full validation must stay manual")
        assertTrue(!workflow.contains("pull_request:"), "full matrix must not trigger on pull_request")
    }
}
