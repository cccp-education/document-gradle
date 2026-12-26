// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.resilience

import io.cucumber.junit.platform.engine.Constants.FEATURES_PROPERTY_NAME
import io.cucumber.junit.platform.engine.Constants.FILTER_TAGS_PROPERTY_NAME
import io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME
import io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME
import org.junit.platform.suite.api.ConfigurationParameter
import org.junit.platform.suite.api.IncludeEngines
import org.junit.platform.suite.api.SelectClasspathResource
import org.junit.platform.suite.api.Suite

@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features/translation_resilience.feature")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "education.cccp.document.translation.resilience")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "pretty")
@ConfigurationParameter(key = FEATURES_PROPERTY_NAME, value = "src/test/resources/features/translation_resilience.feature")
@ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "@translation-resilience")
class TranslationResilienceCucumberRunner
