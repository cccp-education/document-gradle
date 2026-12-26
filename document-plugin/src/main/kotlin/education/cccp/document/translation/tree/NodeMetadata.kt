// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.tree

public data class NodeMetadata(
    val title: String? = null,
    val description: String? = null,
    val tags: List<String>? = null,
    val layout: LayoutType? = null,
)
