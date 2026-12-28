// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import codebase.i18n.TranslationSafetyWrapper
import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService

/**
 * DOC-OUT-3 / CB-I18N-SAFETY — applies the shared N1 safety verdict to a
 * [TranslationService] response. A refused, source-language, placeholder-lost,
 * truncated or PreserveRule-violating response becomes a
 * [TranslationResult.Failure], so [DocumentTranslator] reports the owning block
 * and the delta store keeps it `PENDING` (never a fake `TRANSLATED`).
 */
public class GuardedTranslationService(
    private val delegate: TranslationService,
) : TranslationService {
    override fun translate(request: TranslationRequest): TranslationResult {
        val result = delegate.translate(request)
        return if (result is TranslationResult.Success) {
            TranslationSafetyWrapper.guard(request, result.translatedText)
        } else {
            result
        }
    }
}
