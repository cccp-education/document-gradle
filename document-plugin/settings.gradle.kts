// SPDX-License-Identifier: Apache-2.0
@file:Suppress("UnstableApiUsage")

import java.io.File

pluginManagement {
    repositories {
        // Bootstrap only: the settings plugin resolves itself through these.
        // Local repository is opt-in (`-PuseMavenLocal=true`): a published plugin
        // build must resolve released artifacts, never a stale local shadow.
        if (providers.gradleProperty("useMavenLocal").orNull == "true") {
            mavenLocal()
        }
        gradlePluginPortal()
        mavenCentral()
    }

    // CNV-HYG-3 — source substitution for the `education.cccp.build.*` conventions.
    // Plugin substitution must be declared inside `pluginManagement` so the
    // project plugin markers also resolve from the included source build.
    val conventionsSourceCandidates =
        listOf(
            File(settingsDir, ".deps/conventions-gradle/conventions-plugin"),
            File(settingsDir, "../.deps/conventions-gradle/conventions-plugin"),
            File(settingsDir, "../conventions-gradle/conventions-plugin"),
            File(settingsDir, "../../conventions-gradle/conventions-plugin"),
        )
    val conventionsSource =
        conventionsSourceCandidates.firstOrNull { dir ->
            dir.isDirectory && dir.resolve("settings.gradle.kts").isFile && dir.resolve("build.gradle.kts").isFile
        }
    if (conventionsSource != null) {
        includeBuild(conventionsSource.absolutePath)
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention").version("1.0.0")
    // CNV-20.6 / CNV-21-4 / CNV-25 — channel, repositories, workspace catalogue
    // `ws`, JitPack shim and Central Portal (nmcp) settings are supplied by the
    // shared settings plugin (data below).
    id("education.cccp.build.workspace") version "0.0.61"
}

workspaceConventions {
    catalogVersion = "0.0.279"
    jitpackCatalogVersion = "0.0.266"
    jitpackConventionsVersion = "0.0.57"
    projectName = "document-plugin"
}
