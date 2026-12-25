// SPDX-License-Identifier: Apache-2.0
package document

import org.gradle.api.Project

/** DOC-PRO-ARCH — CLI property helpers shared by the task registrars. */
internal fun cliProp(
    project: Project,
    key: String,
) = project.providers.gradleProperty("document.$key")

internal fun cliFile(
    project: Project,
    key: String,
) = cliProp(project, key).map { project.layout.projectDirectory.file(it) }
