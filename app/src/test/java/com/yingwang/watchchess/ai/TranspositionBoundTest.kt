package com.yingwang.watchchess.ai

import com.yingwang.watchchess.model.*
import org.junit.Assert.*
import org.junit.Test

/**
 * 内置棋手的置换表只能把窗口之内的分数记成准数（EXACT）。
 *
 * 原先着法走完没有截断就一律记 EXACT，取大的结点全都没抬过 alpha（fail-low）时，存进去的其实
 * 只是一道上界；渴望窗口失败后的全窗口重搜会把它当准数取回，按排序第一的着走。
 */
class TranspositionBoundTest {
    @Test fun scoresOutsideTheWindowAreBoundsNotExact() {
        assertEquals(TranspositionTable.EntryType.UPPER_BOUND, ttBound(-10, -10, 50))
        assertEquals(TranspositionTable.EntryType.UPPER_BOUND, ttBound(-300, -10, 50))
        assertEquals(TranspositionTable.EntryType.LOWER_BOUND, ttBound(50, -10, 50))
        assertEquals(TranspositionTable.EntryType.LOWER_BOUND, ttBound(900, -10, 50))
        assertEquals(TranspositionTable.EntryType.EXACT, ttBound(0, -10, 50))
    }

    /** 一个平静的残局，黑方走。双方一步之内都将不死，也没有子可吃。 */
    private fun quietEndgame(): Board {
        fun p(t: PieceType, c: PieceColor, row: Int, col: Int) = Piece(t, c, Position(row, col))
        val red = PieceColor.RED; val black = PieceColor.BLACK
        return Board.createFromPieces(listOf(
            p(PieceType.GENERAL, red, 9, 4), p(PieceType.CHARIOT, red, 9, 0), p(PieceType.HORSE, red, 9, 1),
            p(PieceType.CANNON, red, 7, 1), p(PieceType.SOLDIER, red, 6, 4),
            p(PieceType.GENERAL, black, 0, 4), p(PieceType.ADVISOR, black, 0, 3),
            p(PieceType.CHARIOT, black, 0, 8), p(PieceType.HORSE, black, 0, 7), p(PieceType.SOLDIER, black, 3, 4),
        ), black)
    }

    @Test fun aWindowFarAboveTheTrueScoreStoresNoExactEntries() {
        // 窗口 (50000, 50001) 远高于这个局面的真实分数，宽度又只有 1：任何结点的窗口都套在
        // 它里面，严格落在窗口之内的整数分数不存在，所以表里一条 EXACT 都不该有。
        // 黑方走的根下面，红方走的结点每一着都抬不过 alpha，正是原先会被误记成 EXACT 的那种。
        val ai = ChessAI(maxDepth = 4, timeLimit = 60_000, quiescenceDepth = 2)
        ai.searchRoot(quietEndgame(), depth = 4, alpha = 50_000, beta = 50_001)
        val entries = ai.transpositionTable.entries()
        assertTrue("搜索应当往表里写过东西", entries.any { it.type == TranspositionTable.EntryType.UPPER_BOUND })
        val exact = entries.filter { it.type == TranspositionTable.EntryType.EXACT }
        assertTrue("窗口之外的分数被记成了准数：${exact.take(3).map { it.score }}", exact.isEmpty())
    }
}
