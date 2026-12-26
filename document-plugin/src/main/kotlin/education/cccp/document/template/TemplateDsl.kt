// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.template

import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property

public class TemplateDsl(
    public val templateFile: Property<String>,
    public val variables: MapProperty<String, String>,
    public val failOnMissingVariable: Property<Boolean>,
    public val outputFileName: Property<String>,
)
