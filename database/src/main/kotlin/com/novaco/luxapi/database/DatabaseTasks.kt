package com.novaco.luxapi.database

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.concurrency.AsyncUtils
import org.slf4j.LoggerFactory
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Runs database work on threads that do not depend on server ticks, so it still finishes while
 * the server is stopping.
 */
internal object DatabaseTasks {

    private const val WORKERS = 4
    private const val POLL_MILLIS = 20L

    private val logger = LoggerFactory.getLogger(DatabaseTasks::class.java)
    private val workers = AsyncUtils.newExecutor("LuxAPI-Database", WORKERS)
    private val queries = AsyncUtils.newExecutor("LuxAPI-Query", WORKERS)
    private val lastByKey = ConcurrentHashMap<String, CompletableFuture<*>>()
    private val pending: MutableSet<CompletableFuture<*>> = ConcurrentHashMap.newKeySet()
    private val mainTasks = LinkedBlockingQueue<Runnable>()

    @Volatile
    private var finishing = false

    /**
     * Runs tasks on the main thread: on the next tick, or inside [finish] once ticks have stopped.
     */
    val main = Executor { task ->
        mainTasks.add(task)
        if (!finishing) {
            try {
                LuxAPI.getScheduler().run(Runnable { runMainTasks() })
            } catch (e: RuntimeException) {
                logger.error("Main-thread work is delayed until shutdown because no scheduler is available", e)
            }
        }
    }

    /**
     * Runs [work] on a worker thread after all earlier work for the same [key] has ended.
     */
    fun <T> inOrder(key: String, work: () -> T): CompletableFuture<T> {
        lateinit var result: CompletableFuture<T>
        lastByKey.compute(key) { _, last ->
            val previous: CompletableFuture<*> = last ?: CompletableFuture.completedFuture(null)
            result = previous.handle { _, _ -> }.thenApplyAsync({ work() }, workers)
            result
        }
        result.whenComplete { _, _ -> lastByKey.remove(key, result) }
        return track(result)
    }

    /**
     * Runs a consumer's [work] on its own threads, so slow queries do not delay attributes. The
     * future always completes, and callbacks get the exception [work] threw without a wrapper.
     * [finish] waits for it.
     */
    fun <T> async(work: () -> T?): CompletableFuture<T> {
        val future = CompletableFuture<T>()
        queries.execute {
            try {
                future.complete(work())
            } catch (e: Throwable) {
                future.completeExceptionally(e)
            }
        }
        return track(future)
    }

    /**
     * Makes [finish] wait for [future].
     */
    fun <T> track(future: CompletableFuture<T>): CompletableFuture<T> {
        pending.add(future)
        future.whenComplete { _, _ -> pending.remove(future) }
        return future
    }

    /**
     * Blocks the main thread until all tracked work has ended, running main-thread tasks meanwhile.
     *
     * @return False if work was still left after [timeoutMillis].
     */
    fun finish(timeoutMillis: Long): Boolean {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis)
        finishing = true
        try {
            while (true) {
                runMainTasks()
                if (pending.isEmpty() && mainTasks.isEmpty()) return true
                if (System.nanoTime() >= deadline) return false
                mainTasks.poll(POLL_MILLIS, TimeUnit.MILLISECONDS)?.let(::runMainTask)
            }
        } finally {
            finishing = false
        }
    }

    private fun runMainTasks() {
        while (true) runMainTask(mainTasks.poll() ?: return)
    }

    private fun runMainTask(task: Runnable) {
        try {
            task.run()
        } catch (e: RuntimeException) {
            logger.error("A main-thread database task failed", e)
        }
    }
}
