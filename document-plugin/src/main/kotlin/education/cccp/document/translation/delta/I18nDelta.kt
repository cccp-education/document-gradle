// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.delta

import education.cccp.document.translation.tree.SiteNode

public data class ArticleModification(
    val path: String,
    val oldChecksum: String?,
    val newChecksum: String,
    val translatableSegmentCount: Int,
)

public data class I18nDelta(
    val modifiedArticles: List<ArticleModification>,
    val untouchedArticles: List<SiteNode.Article>,
    val updatedChecksums: Map<String, String>,
) {
    public fun isEmpty(): Boolean = modifiedArticles.isEmpty()
}
