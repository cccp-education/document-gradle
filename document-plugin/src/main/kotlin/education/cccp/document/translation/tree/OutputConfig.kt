// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.tree

public data class OutputConfig(
    val template: String? = null,
    val layout: LayoutType? = null,
    val cssFiles: List<String>? = null,
    val jsFiles: List<String>? = null,
    val assets: PageAssets? = null,
    val theme: ThemeConfig? = null,
)
