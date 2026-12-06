package com.yingwang.watchchess.ai

import com.yingwang.watchchess.model.Move

/**
 * Transposition table for caching board evaluations.
 * Uses array-based storage with depth-preferred replacement policy.
 */
class TranspositionTable(private val maxSize: Int = 1_000_000) {

    enum class EntryType {
        EXACT,      // Exact score
        LOWER_BOUND, // Alpha cutoff (fail-high)
        UPPER_BOUND  // Beta cutoff (fail-low)
    }

    data class Entry(
        val hash: Long,
        val depth: Int,
        val score: Int,
        val type: EntryType,
        val bestMove: Move?
    )

    // Two-bucket table: each slot has a depth-preferred and an always-replace entry
    private val depthTable = arrayOfNulls<Entry>(maxSize)
    private val alwaysTable = arrayOfNulls<Entry>(maxSize)
    private var entryCount = 0

    private fun index(hash: Long): Int = (hash.ushr(1) % maxSize).toInt()

    fun store(hash: Long, depth: Int, score: Int, type: EntryType, bestMove: Move?) {
        val idx = index(hash)
        val entry = Entry(hash, depth, score, type, bestMove)

        val existing = depthTable[idx]
        if (existing == null || existing.hash == hash || depth >= existing.depth) {
            // Depth-preferred: replace if same position, deeper, or empty
            if (existing != null && existing.hash != hash) {
                // Demote old entry to always-replace bucket
                alwaysTable[idx] = existing
            }
            depthTable[idx] = entry
        } else {
            // Doesn't qualify for depth bucket, use always-replace
            alwaysTable[idx] = entry
        }
        entryCount++
    }

    fun probe(hash: Long): Entry? {
        val idx = index(hash)
        depthTable[idx]?.let { if (it.hash == hash) return it }
        alwaysTable[idx]?.let { if (it.hash == hash) return it }
        return null
    }

    fun clear() {
        depthTable.fill(null)
        alwaysTable.fill(null)
        entryCount = 0
    }

    fun size(): Int = entryCount

    /** 表里眼下存着的全部条目。只给单测用，要把两只数组整个扫一遍。 */
    internal fun entries(): List<Entry> = (depthTable.asSequence() + alwaysTable.asSequence()).filterNotNull().toList()
}

/**
 * 一个结点的着法都走完（没有截断）之后，它的分数该按哪一种存。
 *
 * [alpha] 与 [beta] 是进入这个结点时的窗口。分数不高于 alpha，说明每一着都没能抬过它，真实分数
 * 只会更低或相等，是上界；不低于 beta 的是下界；严格落在窗口之内的才是准数。分数一律按红方算，
 * 红方走的结点（取大）与黑方走的结点（取小）同样适用，跟 alphaBeta 开头的探测逻辑对得上。
 */
internal fun ttBound(score: Int, alpha: Int, beta: Int): TranspositionTable.EntryType = when {
    score <= alpha -> TranspositionTable.EntryType.UPPER_BOUND
    score >= beta -> TranspositionTable.EntryType.LOWER_BOUND
    else -> TranspositionTable.EntryType.EXACT
}
