package com.yingwang.watchchess.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 从界面线程调用。世代号隔离旧结果，互斥锁隔离共享引擎的输入输出。 */
internal class GameSearchSession {
    private var generation = 0L
    private var job: Job? = null
    private val engineMutex = Mutex()

    /**
     * 还有一次求着或裁决没跑完。轮到玩家时那次补裁决不亮「思考中」，没有 aiThinking 可看，
     * 就靠它挡住重复发起：后一次会把前一次取消，正在答话的引擎也会被一并杀掉重启。
     */
    val busy: Boolean get() = job?.isActive == true

    fun invalidate() {
        generation++
        job?.cancel()
        job = null
    }

    suspend fun <T> withEngine(block: suspend () -> T): T = engineMutex.withLock { block() }

    fun <T> search(
        scope: CoroutineScope,
        compute: suspend () -> T,
        applyResult: (T) -> Unit,
        finished: () -> Unit,
    ) {
        invalidate()
        val ticket = generation
        job = scope.launch {
            try {
                val result = withEngine {
                    ensureActive()
                    compute()
                }
                ensureActive()
                if (ticket == generation) applyResult(result)
            } finally {
                // 旧任务的 finally 也不能清掉新一局的“思考中”。
                if (ticket == generation) finished()
            }
        }
    }
}
