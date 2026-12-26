// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import education.cccp.document.translation.validation.PlantUmlValidationConfig
import education.cccp.document.translation.validation.TableValidationConfig
import org.gradle.api.provider.Property

public class TranslationDsl(
    public val sourceLanguage: Property<String>,
    public val targetLanguage: Property<String>,
    public val sourceFile: Property<String>,
    public val outputFileName: Property<String>,
    public val llmMode: Property<String>,
    public val batchSourceDir: Property<String>,
    public val batchOutputDir: Property<String>,
    public val batchExcludePaths: Property<String>,
    public val tableValidation: TableValidationConfig,
    public val plantUmlValidation: PlantUmlValidationConfig,
)
