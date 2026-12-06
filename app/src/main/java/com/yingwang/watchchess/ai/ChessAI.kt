package com.yingwang.watchchess.ai

import com.yingwang.watchchess.model.*
import kotlinx.coroutines.*

/**
 * Enhanced Chinese Chess AI using:
 * - Alpha-beta pruning with aspiration windows
 * - Iterative deepening
 * - Transposition tables with Zobrist hashing
 * - Null move pruning
 * - Late move reductions (LMR)
 * - Killer move heuristic
 * - History heuristic
 * - MVV-LVA move ordering
 * - Quiescence search
 * - Opening book
 */
class ChessAI(
    private val maxDepth: Int = 6,
    private val timeLimit: Long = 5000,
    private val quiescenceDepth: Int = 3
) {
    // internal 只为让单测能翻看表里存了什么。
    internal val transpositionTable = TranspositionTable()
    private var nodesSearched = 0
    private var startTime = 0L
    private var shouldStop = false
    // 停不停每隔 STOP_CHECK_NODES 个结点看一次，静态搜索的结点也算在内。原先只在 alphaBeta
    // 里撞上 2048 的整倍数才看，表上一秒才一百多个结点，一等就是十几秒，还常常整个错过。
    private var nextStopCheck = 0
    // 第一层搜完之前不按时限停，否则时限给得紧的档位会一着都拿不出来。
    private var haveResult = false
    // 调用方取消时这里也要停。搜索本身不挂起，只能自己去看外面那个协程还在不在。
    private var job: Job? = null

    // Killer moves: 2 per depth level (sized for maxDepth + check extensions + quiescence)
    private val killerMoves = Array(50) { arrayOfNulls<Move>(2) }

    // History heuristic: [color][fromRow*9+fromCol][toRow*9+toCol]
    private val historyTable = Array(2) { Array(90) { IntArray(90) } }

    companion object {
        private const val INFINITY = 1_000_000
        private const val CHECKMATE_SCORE = 100_000
        private const val NULL_MOVE_REDUCTION = 2
        private const val LMR_THRESHOLD = 4 // reduce after this many moves
        private const val ASPIRATION_WINDOW = 50
        private const val FUTILITY_MARGIN_DEPTH1 = 200
        private const val FUTILITY_MARGIN_DEPTH2 = 400
        private const val CHECK_EXTENSION = 1
        private const val STOP_CHECK_NODES = 64
    }

    suspend fun findBestMove(board: Board, moveHistory: List<Move> = emptyList()): Move? = withContext(Dispatchers.Default) {
        nodesSearched = 0
        startTime = System.currentTimeMillis()
        shouldStop = false
        nextStopCheck = STOP_CHECK_NODES
        haveResult = false
        job = coroutineContext[Job]
        for (i in killerMoves.indices) killerMoves[i].fill(null)
        // Decay history table instead of clearing (preserves knowledge)
        for (c in historyTable.indices) for (f in historyTable[c].indices) for (t in historyTable[c][f].indices) {
            historyTable[c][f][t] = historyTable[c][f][t] / 2
        }

        // Opening book
        if (moveHistory.size < 6) {
            val openingMove = OpeningBook.getOpeningMove(moveHistory)
            if (openingMove != null) {
                val legalMoves = board.getAllLegalMoves()
                val matchedMove = OpeningBook.matchOpeningMove(openingMove, legalMoves)
                if (matchedMove != null) return@withContext matchedMove
            }
        }

        var bestMove: Move? = null
        var bestScore = 0

        // Iterative deepening with aspiration windows
        for (depth in 1..maxDepth) {
            if (shouldStop) break

            val result = if (depth >= 4 && bestMove != null) {
                // Aspiration window search
                var alpha = bestScore - ASPIRATION_WINDOW
                var beta = bestScore + ASPIRATION_WINDOW
                var res = searchRoot(board, depth, alpha, beta)

                // Re-search with full window if failed
                if (res != null && (res.second <= alpha || res.second >= beta)) {
                    res = searchRoot(board, depth, -INFINITY, INFINITY)
                }
                res
            } else {
                searchRoot(board, depth, -INFINITY, INFINITY)
            }

            if (result != null && !shouldStop) {
                bestMove = result.first
                bestScore = result.second
                haveResult = true

                val elapsed = System.currentTimeMillis() - startTime
                println("Depth $depth: score=$bestScore, nodes=$nodesSearched, time=${elapsed}ms")

                if (Math.abs(bestScore) > CHECKMATE_SCORE - 100) break
            }

            if (System.currentTimeMillis() - startTime > timeLimit) {
                shouldStop = true
            }
        }

        // 被取消的搜索不交出半截结果。
        ensureActive()
        bestMove
    }

    private fun pollStop() {
        if (nodesSearched < nextStopCheck) return
        nextStopCheck = nodesSearched + STOP_CHECK_NODES
        if (job?.isActive == false ||
            (haveResult && System.currentTimeMillis() - startTime > timeLimit)) {
            shouldStop = true
        }
    }

    // internal 只为让单测能拿一个指定的窗口直接搜。
    internal fun searchRoot(board: Board, depth: Int, alpha: Int, beta: Int): Pair<Move, Int>? {
        var bestMove: Move? = null
        val isMaximizing = board.currentPlayer == PieceColor.RED
        var bestScore = if (isMaximizing) Int.MIN_VALUE else Int.MAX_VALUE
        var currentAlpha = alpha
        var currentBeta = beta

        val ttEntry = transpositionTable.probe(board.getPositionHash())
        val moves = orderMoves(board, board.getAllLegalMoves(), ttEntry?.bestMove, depth)
        if (moves.isEmpty()) return null

        for (move in moves) {
            if (shouldStop) break

            val newBoard = board.makeMove(move)
            newBoard.currentPlayer = board.currentPlayer.opposite()

            val score = alphaBeta(newBoard, depth - 1, currentAlpha, currentBeta, !isMaximizing, true)
            // 搜到一半被叫停的那一着，分数是半成品，不拿来比。
            if (shouldStop) break

            if (isMaximizing) {
                if (score > bestScore) {
                    bestScore = score
                    bestMove = move
                }
                currentAlpha = maxOf(currentAlpha, score)
            } else {
                if (score < bestScore) {
                    bestScore = score
                    bestMove = move
                }
                currentBeta = minOf(currentBeta, score)
            }
        }

        return if (bestMove != null) Pair(bestMove, bestScore) else null
    }

    private fun alphaBeta(
        board: Board,
        depth: Int,
        alpha: Int,
        beta: Int,
        maximizing: Boolean,
        allowNullMove: Boolean
    ): Int {
        nodesSearched++
        pollStop()
        if (shouldStop) return 0

        // Transposition table lookup
        val hash = board.getPositionHash()
        val ttEntry = transpositionTable.probe(hash)
        if (ttEntry != null && ttEntry.depth >= depth) {
            when (ttEntry.type) {
                TranspositionTable.EntryType.EXACT -> return ttEntry.score
                TranspositionTable.EntryType.LOWER_BOUND -> {
                    if (ttEntry.score >= beta) return ttEntry.score
                }
                TranspositionTable.EntryType.UPPER_BOUND -> {
                    if (ttEntry.score <= alpha) return ttEntry.score
                }
            }
        }

        // Check extension: extend search when in check
        val inCheckNow = board.isInCheck(board.currentPlayer)
        val effectiveDepth = if (inCheckNow) depth + CHECK_EXTENSION else depth

        // Leaf node
        if (effectiveDepth <= 0) {
            return if (quiescenceDepth == 0) Evaluator.evaluate(board)
            else quiescenceSearch(board, alpha, beta, maximizing, quiescenceDepth)
        }

        if (board.noLegalMoveWinner() != null) {
            return if (maximizing) -CHECKMATE_SCORE + (maxDepth - depth)
            else CHECKMATE_SCORE - (maxDepth - depth)
        }

        // Futility pruning: at shallow depths, skip moves that can't possibly raise alpha
        if (!inCheckNow && effectiveDepth <= 2 && Math.abs(alpha) < CHECKMATE_SCORE - 100) {
            val staticEval = Evaluator.evaluate(board)
            val margin = if (effectiveDepth == 1) FUTILITY_MARGIN_DEPTH1 else FUTILITY_MARGIN_DEPTH2
            if (maximizing && staticEval + margin <= alpha) return staticEval
            if (!maximizing && staticEval - margin >= beta) return staticEval
        }

        // Null move pruning: skip our turn and see if opponent can still not beat beta
        // Don't do null move when in check or at shallow depth
        if (allowNullMove && effectiveDepth >= 3 && !inCheckNow) {
            val nullBoard = board.copy()
            nullBoard.currentPlayer = board.currentPlayer.opposite()
            val nullScore = alphaBeta(nullBoard, effectiveDepth - 1 - NULL_MOVE_REDUCTION, alpha, beta, !maximizing, false)
            if (shouldStop) return 0

            if (maximizing && nullScore >= beta) return beta
            if (!maximizing && nullScore <= alpha) return alpha
        }

        val moves = orderMoves(board, board.getAllLegalMoves(), ttEntry?.bestMove, effectiveDepth)
        if (moves.isEmpty()) return Evaluator.evaluate(board)

        var currentAlpha = alpha
        var currentBeta = beta
        var bestScore: Int
        var bestMove: Move? = null

        if (maximizing) {
            bestScore = Int.MIN_VALUE
            for ((moveIndex, move) in moves.withIndex()) {
                if (shouldStop) break

                val newBoard = board.makeMove(move)
                newBoard.currentPlayer = board.currentPlayer.opposite()

                // Late move reduction: search late non-capture moves at reduced depth
                var reduction = 0
                if (moveIndex >= LMR_THRESHOLD && effectiveDepth >= 3 &&
                    !inCheckNow && move.capturedPiece == null) {
                    reduction = 1
                }

                var score = alphaBeta(newBoard, effectiveDepth - 1 - reduction, currentAlpha, currentBeta, false, true)

                // Re-search at full depth if reduced search beats alpha
                if (reduction > 0 && score > currentAlpha && !shouldStop) {
                    score = alphaBeta(newBoard, effectiveDepth - 1, currentAlpha, currentBeta, false, true)
                }
                // 子结点搜到一半被叫停，分数是半成品：不拿来比，也不让它触发截断、记杀手着。
                if (shouldStop) break

                if (score > bestScore) {
                    bestScore = score
                    bestMove = move
                }

                currentAlpha = maxOf(currentAlpha, score)
                if (currentBeta <= currentAlpha) {
                    // Beta cutoff — update killer and history
                    if (move.capturedPiece == null) {
                        updateKillerMoves(effectiveDepth, move)
                        updateHistory(move, effectiveDepth)
                    }
                    if (!shouldStop) transpositionTable.store(hash, effectiveDepth, bestScore, TranspositionTable.EntryType.LOWER_BOUND, bestMove)
                    return bestScore
                }
            }
        } else {
            bestScore = Int.MAX_VALUE
            for ((moveIndex, move) in moves.withIndex()) {
                if (shouldStop) break

                val newBoard = board.makeMove(move)
                newBoard.currentPlayer = board.currentPlayer.opposite()

                var reduction = 0
                if (moveIndex >= LMR_THRESHOLD && effectiveDepth >= 3 &&
                    !inCheckNow && move.capturedPiece == null) {
                    reduction = 1
                }

                var score = alphaBeta(newBoard, effectiveDepth - 1 - reduction, currentAlpha, currentBeta, true, true)

                if (reduction > 0 && score < currentBeta && !shouldStop) {
                    score = alphaBeta(newBoard, effectiveDepth - 1, currentAlpha, currentBeta, true, true)
                }
                if (shouldStop) break

                if (score < bestScore) {
                    bestScore = score
                    bestMove = move
                }

                currentBeta = minOf(currentBeta, score)
                if (currentBeta <= currentAlpha) {
                    if (move.capturedPiece == null) {
                        updateKillerMoves(effectiveDepth, move)
                        updateHistory(move, effectiveDepth)
                    }
                    if (!shouldStop) transpositionTable.store(hash, effectiveDepth, bestScore, TranspositionTable.EntryType.UPPER_BOUND, bestMove)
                    return bestScore
                }
            }
        }

        // 中途停下的那一截分数是半成品（循环可能一着都没走完），存进置换表会带到下一步棋去。
        if (shouldStop) return bestScore
        // 着法走完没有截断，分数也未必是准数：落在进入这个结点时的窗口之外，它就只是一道界。
        // 原先一律记成 EXACT，渴望窗口失败后的全窗口重搜、以及同一局里后面几步，都会把这道界
        // 当准数取回去，于是按排序第一的着走，跟各着真实的好坏无关。
        transpositionTable.store(hash, effectiveDepth, bestScore, ttBound(bestScore, alpha, beta), bestMove)
        return bestScore
    }

    private fun quiescenceSearch(
        board: Board, alpha: Int, beta: Int,
        maximizing: Boolean, depth: Int
    ): Int {
        nodesSearched++
        pollStop()
        if (shouldStop) return 0
        if (depth == 0) return Evaluator.evaluate(board)

        val standPat = Evaluator.evaluate(board)

        if (maximizing) {
            if (standPat >= beta) return beta
            var currentAlpha = maxOf(alpha, standPat)

            val captureMoves = board.getAllLegalMoves().filter { it.isCapture() }
            for (move in orderMoves(board, captureMoves)) {
                val newBoard = board.makeMove(move)
                newBoard.currentPlayer = board.currentPlayer.opposite()
                val score = quiescenceSearch(newBoard, currentAlpha, beta, false, depth - 1)
                currentAlpha = maxOf(currentAlpha, score)
                if (currentAlpha >= beta) return beta
            }
            return currentAlpha
        } else {
            if (standPat <= alpha) return alpha
            var currentBeta = minOf(beta, standPat)

            val captureMoves = board.getAllLegalMoves().filter { it.isCapture() }
            for (move in orderMoves(board, captureMoves)) {
                val newBoard = board.makeMove(move)
                newBoard.currentPlayer = board.currentPlayer.opposite()
                val score = quiescenceSearch(newBoard, alpha, currentBeta, true, depth - 1)
                currentBeta = minOf(currentBeta, score)
                if (currentBeta <= alpha) return alpha
            }
            return currentBeta
        }
    }

    /**
     * Move ordering: TT move > Captures (MVV-LVA) > Killers > History
     */
    private fun orderMoves(board: Board, moves: List<Move>, ttMove: Move? = null, depth: Int = -1): List<Move> {
        return moves.sortedWith(compareByDescending<Move> { move ->
            if (ttMove != null && move == ttMove) return@compareByDescending 100000

            // Killer moves
            if (depth >= 0 && depth < killerMoves.size) {
                if (move == killerMoves[depth][0]) return@compareByDescending 50000
                if (move == killerMoves[depth][1]) return@compareByDescending 45000
            }

            var score = 0

            // Captures: MVV-LVA
            if (move.capturedPiece != null) {
                score += 10000 + move.capturedPiece.type.baseValue * 10 - move.piece.type.baseValue
            }

            // History heuristic for non-captures
            if (move.capturedPiece == null) {
                val colorIdx = move.piece.color.ordinal
                val fromIdx = move.from.row * 9 + move.from.col
                val toIdx = move.to.row * 9 + move.to.col
                score += historyTable[colorIdx][fromIdx][toIdx]
            }

            score
        })
    }

    private fun updateKillerMoves(depth: Int, move: Move) {
        if (depth >= 0 && depth < killerMoves.size) {
            if (killerMoves[depth][0] != move) {
                killerMoves[depth][1] = killerMoves[depth][0]
                killerMoves[depth][0] = move
            }
        }
    }

    private fun updateHistory(move: Move, depth: Int) {
        val colorIdx = move.piece.color.ordinal
        val fromIdx = move.from.row * 9 + move.from.col
        val toIdx = move.to.row * 9 + move.to.col
        historyTable[colorIdx][fromIdx][toIdx] += depth * depth
    }

    fun clearCache() {
        transpositionTable.clear()
        for (c in historyTable.indices) for (f in historyTable[c].indices) historyTable[c][f].fill(0)
    }

    fun getCacheSize(): Int = transpositionTable.size()
}
