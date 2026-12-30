package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.scheduler.LuxTask

/**
 * A task given to a [ManualScheduler].
 *
 * @property period Ticks between two runs, or 0 for a task that runs once.
 */
class ManualTask internal constructor(
    override val id: Int,
    override val isAsync: Boolean,
    val period: Long,
    internal var nextTick: Long,
    private val runnable: Runnable
) : LuxTask {

    /**
     * How often the task has run so far, including a run that threw.
     */
    @Volatile
    var runCount: Int = 0
        private set

    @Volatile
    override var isCancelled: Boolean = false
        private set

    /**
     * Whether the task will still run.
     */
    val isPending: Boolean
        get() = !isCancelled && (period > 0 || runCount == 0)

    override fun cancel() {
        isCancelled = true
    }

    internal fun execute() {
        runCount++
        nextTick += period
        runnable.run()
    }
}
