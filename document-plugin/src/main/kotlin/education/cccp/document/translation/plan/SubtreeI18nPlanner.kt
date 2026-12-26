// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.plan

import education.cccp.document.translation.delta.ArticleModification
import education.cccp.document.translation.delta.I18nDelta
import education.cccp.document.translation.tree.SiteNode
import education.cccp.document.translation.tree.SiteTree

public class SubtreeI18nPlanner(
    private val tree: SiteTree?,
    private val flatArticles: List<SiteNode.Article>?,
    private val beforeChecksums: Map<String, String>,
) {
    public constructor(tree: SiteTree, beforeChecksums: Map<String, String>) : this(tree, null, beforeChecksums)
    public constructor(articles: List<SiteNode.Article>, beforeChecksums: Map<String, String>) : this(null, articles, beforeChecksums)

    public fun computeDelta(
        afterChecksums: Map<String, String>,
        subtreePath: String? = null,
    ): I18nDelta {
        val articles = scopedArticles(subtreePath)
        val modified = mutableListOf<ArticleModification>()
        val untouched = mutableListOf<SiteNode.Article>()

        for (article in articles) {
            val path = article.path
            val before = beforeChecksums[path]
            val after = afterChecksums[path]
            if (after == null) continue
            if (before == after) {
                untouched.add(article)
            } else {
                modified.add(
                    ArticleModification(
                        path = path,
                        oldChecksum = before,
                        newChecksum = after,
                        translatableSegmentCount = article.content?.translatableSegments()?.size ?: 0,
                    ),
                )
            }
        }

        return I18nDelta(modified, untouched, afterChecksums)
    }

    private fun scopedArticles(subtreePath: String?): List<SiteNode.Article> {
        if (tree != null) {
            return if (subtreePath != null) {
                tree.findSubtree(subtreePath)?.leaves() ?: emptyList()
            } else {
                tree.leaves()
            }
        }
        return flatArticles ?: emptyList()
    }
}
