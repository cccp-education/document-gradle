// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.validation

import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService
import education.cccp.document.translation.FakeTranslationService

class CorruptingTranslationService(
    private val delegate: TranslationService = FakeTranslationService(" [EN]"),
    private val corruptions: MutableMap<String, String> = mutableMapOf(),
) : TranslationService {
    fun corrupt(
        sourceText: String,
        corruptedText: String,
    ) {
        corruptions[sourceText] = corruptedText
    }

    override fun translate(request: TranslationRequest): TranslationResult =
        if (corruptions.containsKey(request.sourceText)) {
            TranslationResult.Success(corruptions[request.sourceText]!!)
        } else {
            delegate.translate(request)
        }
}
