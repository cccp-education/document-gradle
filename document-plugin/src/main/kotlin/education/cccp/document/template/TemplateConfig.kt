// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.template

public data class TemplateConfig(
    val templateFile: String,
    val variables: Map<String, String> = emptyMap(),
    val outputFileName: String = "document",
    val failOnMissingVariable: Boolean = true,
)
