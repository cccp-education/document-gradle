// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.tree

public data class PageAssets(
    val css: List<AssetRef>? = null,
    val js: List<AssetRef>? = null,
) {
    public fun merge(parent: PageAssets?): PageAssets {
        if (parent == null) return this
        return PageAssets(
            css = css ?: parent.css,
            js = js ?: parent.js,
        )
    }
}
