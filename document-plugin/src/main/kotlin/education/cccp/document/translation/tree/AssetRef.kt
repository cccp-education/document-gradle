// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.tree

public data class AssetRef(
    val path: String,
    val integrity: String? = null,
    val async: Boolean? = null,
    val defer: Boolean? = null,
)
