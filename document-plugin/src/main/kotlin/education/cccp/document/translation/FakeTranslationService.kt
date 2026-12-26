// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService

public class FakeTranslationService(
    private val suffix: String = " [EN]",
) : TranslationService {
    override fun translate(request: TranslationRequest): TranslationResult = TranslationResult.Success(request.sourceText + suffix)
}
