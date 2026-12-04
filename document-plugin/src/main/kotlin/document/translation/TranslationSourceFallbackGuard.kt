package document.translation

/**
 * Measured source fallbacks in a rendered translation.
 *
 * [blockIndices] index the **source** top-level blocks (the same keys used by
 * `BlockChecksum`), so a caller can store exactly those blocks `PENDING`.
 */
data class SourceFallbackReport(
    val violations: List<String>,
    val frontmatterViolations: List<String>,
    val blockIndices: Set<Int>,
    /**
     * The rendered article is byte-equivalent to the source in frontmatter and
     * every block: the provider refused the whole translation. A partial rebuild
     * may tolerate a single preserved block, never a total echo.
     */
    val totalSourceEcho: Boolean,
) {
    val isEmpty: Boolean get() = violations.isEmpty()
    val blockKeys: Set<String> get() = blockIndices.map(Int::toString).toSet()

    companion object {
        val NONE = SourceFallbackReport(emptyList(), emptyList(), emptySet(), false)
    }
}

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

    /** A quoted PlantUML label carrying at least one letter. */
    private val PLANTUML_QUOTED_LABEL = Regex("\"[^\"]*\\p{L}[^\"]*\"")

    /** Directive, note, activity or sequence-message forms (the port's surfaces). */
    private val PLANTUML_SURFACE =
        Regex(
            """(?m)^\s*(?:title|header|footer|caption)\s+\S""" +
                """|^\s*note\b""" +
                """|^\s*:.*;\s*$""" +
                """|\S+\s*(?:->|-->|<-|\.\.>|==>)\s*\S+\s*:\s*\S""",
        )

    /**
     * Strict guard: any source fallback is fatal. Used for the **delta** of an
     * already validated variant — writing the source over it would lose content.
     */
    fun requireNoSourceFallback(
        sourceArticle: PivotArticle,
        renderedContent: String,
        sourceLanguage: String,
        targetLanguage: String,
        articleLabel: String,
        parser: AsciiDocParser = AsciiDocParser(),
    ) {
        val report = detect(sourceArticle, renderedContent, sourceLanguage, targetLanguage, parser)
        if (!report.isEmpty) {
            throw TranslationException(sourceFallbackMessage(articleLabel, targetLanguage, report))
        }
    }

    /**
     * Full-rebuild guard: the variant has no validated translation yet (absent
     * file or reset block store), so a provider that preserves one French block
     * must not lose the whole rebuild. The preserved block **is** written
     * unchanged and returned as a PENDING key; the next delta re-attempts it.
     *
     * Two cases stay strict because they cannot be represented as a PENDING
     * block or would publish a non-translated article:
     *  - a frontmatter source fallback (no per-block retry mechanism), and
     *  - a total source echo (the provider refused the whole article).
     *
     * @return the source block keys (as `BlockChecksum` keys) to store PENDING.
     */
    fun requireNoSourceFallbackOnRebuild(
        sourceArticle: PivotArticle,
        renderedContent: String,
        sourceLanguage: String,
        targetLanguage: String,
        articleLabel: String,
        parser: AsciiDocParser = AsciiDocParser(),
    ): Set<String> {
        val report = detect(sourceArticle, renderedContent, sourceLanguage, targetLanguage, parser)
        if (report.isEmpty) return emptySet()
        if (report.frontmatterViolations.isNotEmpty() || report.totalSourceEcho) {
            throw TranslationException(sourceFallbackMessage(articleLabel, targetLanguage, report))
        }
        return report.blockKeys
    }

    fun detect(
        sourceArticle: PivotArticle,
        renderedContent: String,
        sourceLanguage: String,
        targetLanguage: String,
        parser: AsciiDocParser = AsciiDocParser(),
    ): SourceFallbackReport {
        if (sourceLanguage == targetLanguage || sourceLanguage != FRENCH) return SourceFallbackReport.NONE

        val rendered = parser.parse(renderedContent)
        val violations = mutableListOf<String>()
        val frontmatterViolations = mutableListOf<String>()

        val sameFrontmatter =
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
                            frontmatterViolations += "frontmatter.$name"
                        }
                    }
                    fields.all { (_, pair) -> normalize(pair.first) == normalize(pair.second) }
                }

        val blockIndices = mutableSetOf<Int>()
        var sameBlocks = sourceArticle.blocks.size == rendered.blocks.size
        if (sourceArticle.blocks.size == rendered.blocks.size) {
            sourceArticle.blocks.forEachIndexed { index, source ->
                val renderedBlock = rendered.blocks[index]
                if (blockSignature(source) != blockSignature(renderedBlock)) {
                    sameBlocks = false
                }
                if (isTranslatableLeaf(source) && isSourceFallback(blockSignature(source), blockSignature(renderedBlock))) {
                    violations += "block[$index]"
                    blockIndices += index
                }
            }
        }

        return SourceFallbackReport(
            violations = violations,
            frontmatterViolations = frontmatterViolations,
            blockIndices = blockIndices,
            totalSourceEcho = sameFrontmatter && sameBlocks && violations.isNotEmpty(),
        )
    }

    private fun sourceFallbackMessage(
        articleLabel: String,
        targetLanguage: String,
        report: SourceFallbackReport,
    ): String =
        "Translation of '$articleLabel' returned the source text unchanged for: " +
            "${report.violations.joinToString(", ")} (target=$targetLanguage). " +
            "The validated variant is preserved and the block stays PENDING."

    private fun isTranslatableLeaf(block: PivotBlock): Boolean =
        when {
            block is PivotBlock.Source && block.language.equals("plantuml", ignoreCase = true) ->
                hasPlantumlTranslatableSurface(block.content)
            else -> block.translatable
        }

    /**
     * DOC-SOURCE-FALLBACK — a PlantUML block is only a translatable leaf when it
     * carries an actual translatable **surface** (quoted label, directive, note,
     * sequence message, activity, state description). A pure code diagram (salt
     * UI tree, class identifiers, a directory listing) has nothing to translate:
     * its byte-identical output is correct, not a source fallback. Without this
     * distinction a salt tree containing the directory `en` was flagged as French
     * prose forever (`vi/0095` block 8).
     */
    private fun hasPlantumlTranslatableSurface(content: String): Boolean =
        PLANTUML_SURFACE.containsMatchIn(content) || PLANTUML_QUOTED_LABEL.containsMatchIn(content)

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
