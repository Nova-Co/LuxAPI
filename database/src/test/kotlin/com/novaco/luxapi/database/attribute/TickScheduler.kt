package com.novaco.luxapi.database.attribute

import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.commons.scheduler.LuxTask
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit

/**
 * Scheduler whose main thread is the test thread: main tasks only run inside [tick].
 */
class TickScheduler : LuxScheduler {

    private val mainTasks = ConcurrentLinkedQueue<Runnable>()

    /**
     * Repeating tasks in the order they were scheduled.
     */
    val repeating = mutableListOf<Task>()

    /**
     * Runs every waiting main-thread task.
     */
    fun tick() {
        while (true) (mainTasks.poll() ?: return).run()
    }

    /**
     * Ticks until [condition] holds, or fails after five seconds.
     */
    fun tickUntil(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!condition()) {
            check(System.nanoTime() < deadline) { "Timed out waiting for a condition." }
            tick()
            Thread.sleep(1)
        }
    }

    /**
     * Ticks until [future] is done and returns its result.
     */
    fun <T> await(future: CompletableFuture<T>): T {
        tickUntil { future.isDone }
        return future.join()
    }

    override fun run(runnable: Runnable): LuxTask {
        mainTasks.add(runnable)
        return Task(runnable)
    }

    override fun runRepeating(delayTicks: Long, periodTicks: Long, runnable: Runnable): LuxTask =
        Task(runnable, periodTicks).also(repeating::add)

    override fun runRepeatingAsync(delayTicks: Long, periodTicks: Long, runnable: Runnable): LuxTask =
        runRepeating(delayTicks, periodTicks, runnable)

    override fun runAsync(runnable: Runnable): LuxTask = throw UnsupportedOperationException()
    override fun runLater(delayTicks: Long, runnable: Runnable): LuxTask = throw UnsupportedOperationException()
    override fun runLaterAsync(delayTicks: Long, runnable: Runnable): LuxTask = throw UnsupportedOperationException()
    override fun cancelAll() {}

    /**
     * A scheduled task that remembers whether it was cancelled.
     */
    class Task(val runnable: Runnable, val period: Long = 0) : LuxTask {
        override val id = 0
        override var isCancelled = false
        override val isAsync = false
        override fun cancel() {
            isCancelled = true
        }
    }
}
