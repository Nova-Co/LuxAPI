package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.scheduler.LuxScheduler
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/**
 * A scheduler whose time only moves when the test calls [tick].
 *
 * Asynchronous tasks run in the same tick on the test's own thread, so results never depend on
 * timing. A task that waits for another task, for example with `join()`, therefore never ends. Tasks
 * may be added from any thread.
 */
class ManualScheduler : LuxScheduler {

    private val lock = Any()
    private val scheduled = mutableListOf<ManualTask>()
    private var ticking = false

    /**
     * The number of ticks that have passed.
     */
    @Volatile
    var currentTick: Long = 0
        private set

    /**
     * Every task scheduled so far, in the order they were added.
     */
    val tasks: List<ManualTask>
        get() = synchronized(lock) { scheduled.toList() }

    /**
     * The tasks that will still run.
     */
    val pendingTasks: List<ManualTask>
        get() = tasks.filter { it.isPending }

    /**
     * Lets [count] ticks pass and runs the tasks that are due, in the order they were added. A task
     * added meanwhile waits for the next tick.
     *
     * If a task throws, the other tasks of that tick still run. Then this method throws the first
     * error, with any others as suppressed exceptions.
     *
     * @throws IllegalStateException If a task calls this.
     */
    @JvmOverloads
    fun tick(count: Int = 1) {
        require(count > 0) { "The number of ticks must be at least 1" }
        repeat(count) { tickOnce() }
    }

    /**
     * Ticks until [condition] is true. Use this to wait for work on real threads, such as a database
     * call. To let time pass, use [tick].
     *
     * @param timeoutMillis How long to wait, in real milliseconds.
     * @throws AssertionError If the time is over and [condition] is still false.
     */
    @JvmOverloads
    fun tickUntil(timeoutMillis: Long = DEFAULT_TIMEOUT, condition: () -> Boolean) {
        tickUntil(timeoutMillis, "The condition was still false", condition)
    }

    /**
     * Ticks until [future] is done and returns its result.
     *
     * @throws java.util.concurrent.CompletionException If the future failed.
     * @throws AssertionError If the future is not done after 5 seconds.
     */
    fun <T> await(future: CompletableFuture<T>): T {
        tickUntil(DEFAULT_TIMEOUT, "The future was not done") { future.isDone }
        return future.join()
    }

    override fun run(runnable: Runnable): ManualTask = schedule(false, 1, 0, runnable)

    override fun runAsync(runnable: Runnable): ManualTask = schedule(true, 1, 0, runnable)

    override fun runLater(delayTicks: Long, runnable: Runnable): ManualTask =
        schedule(false, delayTicks, 0, runnable)

    override fun runLaterAsync(delayTicks: Long, runnable: Runnable): ManualTask =
        schedule(true, delayTicks, 0, runnable)

    override fun runRepeating(delayTicks: Long, periodTicks: Long, runnable: Runnable): ManualTask =
        schedule(false, delayTicks, periodTicks.coerceAtLeast(1), runnable)

    override fun runRepeatingAsync(delayTicks: Long, periodTicks: Long, runnable: Runnable): ManualTask =
        schedule(true, delayTicks, periodTicks.coerceAtLeast(1), runnable)

    override fun cancelAll() {
        pendingTasks.forEach { it.cancel() }
    }

    private fun schedule(async: Boolean, delay: Long, period: Long, runnable: Runnable): ManualTask =
        synchronized(lock) {
            val task = ManualTask(scheduled.size + 1, async, period, currentTick + delay.coerceAtLeast(1), runnable)
            scheduled += task
            task
        }

    private fun tickOnce() {
        val due = synchronized(lock) {
            check(!ticking) { "A task must not call tick(), tickUntil() or await() itself" }
            ticking = true
            currentTick++
            scheduled.filter { it.isPending && it.nextTick <= currentTick }
        }

        try {
            runAll(due.map { task -> { if (!task.isCancelled) task.execute() } })
        } finally {
            synchronized(lock) { ticking = false }
        }
    }

    private fun tickUntil(timeoutMillis: Long, problem: String, condition: () -> Boolean) {
        val start = System.nanoTime()
        while (!condition()) {
            if (System.nanoTime() - start >= TimeUnit.MILLISECONDS.toNanos(timeoutMillis)) {
                throw AssertionError("$problem after $timeoutMillis ms")
            }
            tickOnce()
            Thread.sleep(1)
        }
    }

    private companion object {
        const val DEFAULT_TIMEOUT = 5000L
    }
}
