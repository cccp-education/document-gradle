// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.tree

import io.cucumber.junit.platform.engine.Constants.FEATURES_PROPERTY_NAME
import io.cucumber.junit.platform.engine.Constants.FILTER_TAGS_PROPERTY_NAME
import io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME
import io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME
import org.junit.platform.suite.api.ConfigurationParameter
import org.junit.platform.suite.api.IncludeEngines
import org.junit.platform.suite.api.SelectClasspathResource
import org.junit.platform.suite.api.Suite

/** GBL-010 G-2 — the article AST tree (article → document → plantuml leaves). */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features/article_tree.feature")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "education.cccp.document.translation.tree")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "pretty")
@ConfigurationParameter(key = FEATURES_PROPERTY_NAME, value = "src/test/resources/features/article_tree.feature")
@ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "@article-tree")
class ArticleTreeCucumberRunner
