// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.ci

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.text.Charsets.UTF_8

/**
 * CNV-25 — CI isolation + Central Portal centralization guard.
 *
 * The GitHub runner has no `~/.gradle/gradle.properties`. If
 * `settings.gradle.kts` hard-fails when the credentials are absent, **every**
 * `./gradlew` invocation dies at configuration time and no test ever runs —
 * the whole "Local = Build, Tests = CI" rule is neutralised
 * (bakery `BKY-CI-ISOLATION`, S-243; recurring here since ≥ 2026-09-25).
 *
 * Since CNV-25 the nmcp settings plugin and credentials are centralized by the
 * `education.cccp.build.workspace` settings convention: this guard proves the
 * script delegates to it and carries no local nmcp/credential block, so an
 * isolated checkout configures (and therefore tests).
 */
class SettingsCredentialIsolationTest {
    private val pluginDir = File(System.getProperty("user.dir")).absoluteFile

    private val settingsText: String
        get() = pluginDir.resolve("settings.gradle.kts").readText(UTF_8)

    @Test
    fun `settings must not hard-fail when credentials are absent`() {
        val verdict = SettingsCredentialPolicy.check(settingsText)

        assertThat(verdict.tolerant)
            .withFailMessage(verdict.message)
            .isTrue()
    }

    @Test
    fun `settings delegates the Central Portal to the workspace convention`() {
        val verdict = SettingsCredentialPolicy.check(settingsText)

        assertThat(verdict.tolerant)
            .withFailMessage(verdict.message)
            .isTrue()
        assertThat(settingsText).contains("education.cccp.build.workspace")
        assertThat(settingsText).contains("workspaceConventions")
        assertThat(settingsText).doesNotContain("com.gradleup.nmcp.settings")
        assertThat(settingsText).doesNotContain("nmcpSettings")
        assertThat(settingsText).doesNotContain("ossrhUsername")
    }
}
