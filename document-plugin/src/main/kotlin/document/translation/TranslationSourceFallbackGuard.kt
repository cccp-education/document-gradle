package document.translation

/**
 * DOC-SOURCE-FALLBACK (S-298) — a translation that returns the **source text
 * unchanged** must never be written over a validated variant.
 *
 * On cheroliv.com (2026-12-01) a delta run on `ar` wrote the French source back
 * into 13 articles: the LLM answered `TranslationResult.Success` with the source
 * fragment, so the store marked the block `TRANSLATED` and the validated Arabic
 * was overwritten (front matter and `[plantuml]` labels). This violates the Ink
 * Economy Law (never overwrite a validated result) and loses content.
 *
 * The guard is conservative: it only flags a source fallback when the source
 * fragment looks like French prose (at least two tokens and a French function
 * word). Identifiers, brand names, code blocks and French-source fragments left
 * identical by a legitimate technical translation are not flagged.
 */
object TranslationSourceFallbackGuard {
    private const val FRENCH = "fr"

    private val FRENCH_STOPWORDS =
        setOf(
            "le",
            "la",
            "les",
            "des",
            "du",
            "de",
            "pour",
            "avec",
            "dans",
            "sur",
            "est",
            "sont",
            "une",
            "un",
            "et",
            "ou",
            "qui",
            "que",
            "au",
            "aux",
            "ce",
            "cette",
            "ces",
            "nous",
            "vous",
            "il",
            "elle",
            "ils",
            "elles",
            "pas",
            "plus",
            "moins",
            "être",
            "avoir",
            "fait",
            "faire",
            "tout",
            "tous",
            "toutes",
            "en",
            "y",
            "dont",
            "où",
            "mais",
            "donc",
            "ni",
            "car",
            "mon",
            "ma",
            "mes",
            "notre",
        )

    private val TOKEN_SEPARATOR = Regex("""[^\p{L}']+""")

    fun requireNoSourceFallback(
        sourceArticle: PivotArticle,
        renderedContent: String,
        sourceLanguage: String,
        targetLanguage: String,
        articleLabel: String,
        parser: AsciiDocParser = AsciiDocParser(),
    ) {
        if (sourceLanguage == targetLanguage || sourceLanguage != FRENCH) return

        val rendered = parser.parse(renderedContent)
        val violations = mutableListOf<String>()

        sourceArticle.frontmatter
            .let { source ->
                val renderedFrontmatter = rendered.frontmatter
                val fields =
                    listOf(
                        "title" to (source.title to renderedFrontmatter.title),
                        "summary" to (
                            source.jbakeAttributes["summary"].orEmpty() to
                                renderedFrontmatter.jbakeAttributes["summary"].orEmpty()
                        ),
                        "description" to (
                            source.jbakeAttributes["description"].orEmpty() to
                                renderedFrontmatter.jbakeAttributes["description"].orEmpty()
                        ),
                    )
                fields.forEach { (name, pair) ->
                    if (isSourceFallback(pair.first, pair.second)) {
                        violations += "frontmatter.$name"
                    }
                }
            }

        if (sourceArticle.blocks.size == rendered.blocks.size) {
            sourceArticle.blocks.forEachIndexed { index, source ->
                val renderedBlock = rendered.blocks[index]
                if (isTranslatableLeaf(source) && isSourceFallback(blockSignature(source), blockSignature(renderedBlock))) {
                    violations += "block[$index]"
                }
            }
        }

        if (violations.isNotEmpty()) {
            throw TranslationException(
                "Translation of '$articleLabel' returned the source text unchanged for: " +
                    "${violations.joinToString(", ")} (target=$targetLanguage). " +
                    "The validated variant is preserved and the block stays PENDING.",
            )
        }
    }

    private fun isTranslatableLeaf(block: PivotBlock): Boolean =
        block.translatable ||
            (block is PivotBlock.Source && block.language.equals("plantuml", ignoreCase = true))

    private fun isSourceFallback(
        source: String,
        rendered: String,
    ): Boolean {
        if (!looksLikeFrenchProse(source)) return false
        return normalize(source) == normalize(rendered)
    }

    private fun looksLikeFrenchProse(text: String): Boolean {
        val tokens =
            text
                .lowercase()
                .split(TOKEN_SEPARATOR)
                .filter { it.isNotBlank() }
        if (tokens.size < 2) return false
        return tokens.any { it in FRENCH_STOPWORDS }
    }

    private fun normalize(text: String): String = text.trim().replace(Regex("""\s+"""), " ")

    private fun blockSignature(block: PivotBlock): String =
        when (block) {
            is PivotBlock.Heading -> block.text
            is PivotBlock.Paragraph -> inlineSignature(block.inline)
            is PivotBlock.ListBlock -> block.items.joinToString("\n", transform = ::inlineSignature)
            is PivotBlock.Table ->
                (block.header + block.rows.flatten()).joinToString("\n", transform = ::inlineSignature)
            is PivotBlock.Admonition -> block.blocks.joinToString("\n", transform = ::blockSignature)
            is PivotBlock.DescriptionList ->
                block.items.joinToString("\n") {
                    inlineSignature(it.term) + "\n" + inlineSignature(it.definition)
                }
            is PivotBlock.Source -> if (block.language.equals("plantuml", ignoreCase = true)) block.content else ""
            is PivotBlock.BlockMacro, PivotBlock.Hr -> ""
        }

    private fun inlineSignature(inlines: List<PivotInline>): String =
        inlines.joinToString("") {
            when (it) {
                is PivotInline.Text -> it.text
                is PivotInline.Bold -> it.text
                is PivotInline.Code -> it.text
                is PivotInline.Link -> it.label
                PivotInline.LineBreak -> "\n"
            }
        }
}
