// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.batch

import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

public class BatchDsl(
    public val sourceDir: Property<String>,
    public val outputDir: Property<String>,
    public val formats: ListProperty<String>,
    public val recursive: Property<Boolean>,
)
