// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.ci

/**
 * CNV-25 — purity guard over the borough's own settings script.
 *
 * The Central Portal (nmcp) configuration is centralized by the
 * `education.cccp.build.workspace` settings convention: the sub-build settings
 * script delegates credentials, publishing type and the nmcp plugin to the
 * convention and only carries `workspaceConventions` data. The historical
 * hard-fail on a missing credential (`?: error("ossrhUsername not found")`)
 * broke **every** `./gradlew` invocation on an isolated CI checkout — the
 * convention keeps credentials optional at configuration time.
 *
 * The policy is a pure function of the settings text so it is unit-testable
 * without a Gradle build (no Gradle types, no I/O).
 */
object SettingsCredentialPolicy {
    /** The historical hard-fail this guard forbids. */
    private val HARD_FAIL = Regex("""\?:\s*error\s*\(\s*["']ossrh(Username|Password)""")

    private val OSSRH_KEY = Regex("""ossrh(Username|Password)""")

    private val NMCP_SETTINGS_PLUGIN = Regex("""com\.gradleup\.nmcp\.settings""")

    private val LOCAL_NMCP_BLOCK = Regex("""\bnmcpSettings\s*\{""")

    private val WORKSPACE_PLUGIN = Regex("""education\.cccp\.build\.workspace""")

    data class Verdict(
        val tolerant: Boolean,
        val message: String,
    )

    /**
     * @return a tolerant verdict when the settings script delegates the Central
     *   Portal to the workspace settings convention without a local nmcp block
     *   or credential read.
     */
    fun check(settingsText: String): Verdict {
        val hardFail = HARD_FAIL.find(settingsText)
        if (hardFail != null) {
            return Verdict(
                false,
                "settings.gradle.kts hard-fails on a missing credential " +
                    "('${hardFail.value}…') — an isolated CI checkout (no " +
                    "~/.gradle/gradle.properties) cannot even configure the build. " +
                    "Use the centralized workspace settings convention (CNV-25).",
            )
        }

        if (
            NMCP_SETTINGS_PLUGIN.containsMatchIn(settingsText) ||
            LOCAL_NMCP_BLOCK.containsMatchIn(settingsText) ||
            OSSRH_KEY.containsMatchIn(settingsText)
        ) {
            return Verdict(
                false,
                "settings.gradle.kts still carries local nmcp/ossrh settings — " +
                    "Central Portal configuration must stay centralized in " +
                    "'education.cccp.build.workspace' (CNV-25).",
            )
        }

        if (!WORKSPACE_PLUGIN.containsMatchIn(settingsText)) {
            return Verdict(
                false,
                "settings.gradle.kts no longer applies 'education.cccp.build.workspace' — " +
                    "the publishing path was removed instead of centralized.",
            )
        }

        return Verdict(
            true,
            "settings.gradle.kts delegates the Central Portal to the workspace convention (CI-safe).",
        )
    }
}
