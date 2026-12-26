// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.delta

import education.cccp.document.translation.PivotBlock
import education.cccp.document.translation.PivotInline
import java.security.MessageDigest

public enum class BlockTranslationStatus { TRANSLATED, PENDING }

public data class BlockChecksumEntry(
    val hash: String,
    val status: BlockTranslationStatus,
) {
    public companion object {
        public fun parse(raw: String): BlockChecksumEntry {
            val parts = raw.split(":", limit = 2)
            val hash = parts[0]
            val status =
                if (parts.size > 1) {
                    try {
                        BlockTranslationStatus.valueOf(parts[1])
                    } catch (_: IllegalArgumentException) {
                        BlockTranslationStatus.PENDING
                    }
                } else {
                    BlockTranslationStatus.PENDING
                }
            return BlockChecksumEntry(hash, status)
        }
    }

    public fun serialize(): String = "$hash:$status"
}

public object BlockChecksum {
    public fun sha256(block: PivotBlock): String {
        val payload = serialize(block)
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(payload.toByteArray())
        return hash.joinToString("") { "%02x".format(it) }
    }

    public fun computeForBlocks(blocks: List<PivotBlock>): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        blocks.forEachIndexed { index, block ->
            if (isChecksumRelevant(block)) {
                result[index.toString()] = sha256(block)
            }
        }
        return result
    }

    /**
     * DOC-TRANSLATE-RESILIENCE — a block whose LLM call failed must stay
     * `PENDING`, never be promoted to `TRANSLATED`. Otherwise the delta freezes
     * the silent French fallback forever (`BlockDelta` preserves a
     * `TRANSLATED` block with an unchanged hash) and the batch reports "0 errors"
     * without ever converging.
     *
     * Pure: the translator reports the offending top-level block indices, this
     * maps them to `PENDING`; every other current block is `TRANSLATED`.
     */
    public fun resolveStatuses(
        currentHashes: Map<String, String>,
        failedBlockKeys: Set<String>,
    ): Map<String, BlockChecksumEntry> =
        currentHashes.mapValues { (key, hash) ->
            val status =
                if (key in failedBlockKeys) {
                    BlockTranslationStatus.PENDING
                } else {
                    BlockTranslationStatus.TRANSLATED
                }
            BlockChecksumEntry(hash, status)
        }

    private fun isChecksumRelevant(block: PivotBlock): Boolean =
        when (block) {
            is PivotBlock.Heading -> true
            is PivotBlock.Paragraph -> true
            is PivotBlock.ListBlock -> true
            is PivotBlock.Table -> true
            is PivotBlock.Admonition -> true
            is PivotBlock.Source -> true
            is PivotBlock.DescriptionList -> true
            is PivotBlock.BlockMacro -> false
            PivotBlock.Hr -> false
        }

    private fun serialize(block: PivotBlock): String =
        when (block) {
            is PivotBlock.Heading -> "H${block.level}:${block.text}"
            is PivotBlock.Paragraph -> "P:${serializeInlines(block.inline)}"
            is PivotBlock.ListBlock -> "L:${block.ordered}:${block.items.map { serializeInlines(it) }.joinToString("|")}"
            is PivotBlock.Table -> "T:${serializeRows(block.header)}:${block.rows.map { serializeRows(it) }.joinToString("|")}"
            is PivotBlock.Admonition -> "A:${block.kind}:${block.blocks.map { serialize(it) }.joinToString("|")}"
            is PivotBlock.Source -> "S:${block.language}:${block.content}"
            is PivotBlock.DescriptionList -> "D:${block.items.map { serializeInlines(it.term) + "=" + serializeInlines(it.definition) }.joinToString("|")}"
            is PivotBlock.BlockMacro -> "M:${block.name}:${block.target}"
            PivotBlock.Hr -> "HR"
        }

    private fun serializeInlines(inlines: List<PivotInline>): String = inlines.joinToString("|") { serializeInline(it) }

    private fun serializeRows(rows: List<List<PivotInline>>): String = rows.joinToString("|") { serializeInlines(it) }

    private fun serializeInline(inline: PivotInline): String =
        when (inline) {
            is PivotInline.Text -> "T:${inline.text}"
            is PivotInline.Bold -> "B:${inline.text}"
            is PivotInline.Code -> "C:${inline.text}"
            is PivotInline.Link -> "L:${inline.url}:${inline.label}"
            PivotInline.LineBreak -> "BR"
        }
}
