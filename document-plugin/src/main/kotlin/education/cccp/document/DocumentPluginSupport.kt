// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.api.services.BuildServiceSpec

/**
 * DOC-PRO-ARCH P1-3 — registers the per-build AsciidoctorJ runtime service.
 *
 * Gradle owns the lifecycle: one instance per build, shared by every task that
 * declares `usesService`, closed when the build finishes. `maxParallelUsages`
 * is 1 because a JRuby AsciidoctorJ instance is not safe for concurrent use.
 */
internal fun registerAsciidoctorService(project: Project): Provider<AsciidoctorBuildService> =
    project.gradle.sharedServices.registerIfAbsent(
        AsciidoctorBuildService.SERVICE_NAME,
        AsciidoctorBuildService::class.java,
    ) { spec: BuildServiceSpec<AsciidoctorBuildService.Params> ->
        spec.maxParallelUsages.set(1)
    }

/** DOC-PRO-ARCH — CLI property helpers shared by the task registrars. */
internal fun cliProp(
    project: Project,
    key: String,
) = project.providers.gradleProperty("document.$key")

internal fun cliFile(
    project: Project,
    key: String,
) = cliProp(project, key).map { project.layout.projectDirectory.file(it) }
