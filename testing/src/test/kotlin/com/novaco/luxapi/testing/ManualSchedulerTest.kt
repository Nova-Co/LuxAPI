package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.scheduler.LuxTask
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class ManualSchedulerTest {

    private val scheduler = ManualScheduler()

    @Test
    fun `a task runs on the next tick, not before`() {
        var count = 0
        val task = scheduler.run { count++ }
        assertEquals(0, count)
        assertTrue(scheduler.pendingTasks.single() === task)

        scheduler.tick()
        assertEquals(1, count)
        assertFalse(task.isAsync)
        assertFalse(task.isCancelled)
        assertTrue(scheduler.pendingTasks.isEmpty())

        scheduler.tick()
        assertEquals(1, count)
        assertEquals(2, scheduler.currentTick)
    }

    @Test
    fun `a delayed task runs on exactly its tick`() {
        var later = 0
        var now = 0
        scheduler.runLater(2) { later++ }
        scheduler.runLater(0) { now++ }

        val counts = List(3) {
            scheduler.tick()
            later
        }

        assertEquals(listOf(0, 1, 1), counts)
        assertEquals(1, now)
    }

    @Test
    fun `a cancelled task never runs`() {
        var count = 0
        val task = scheduler.runLater(2) { count++ }
        assertFalse(task.isCancelled)

        task.cancel()
        scheduler.tick(5)

        assertTrue(task.isCancelled)
        assertEquals(0, count)
    }

    @Test
    fun `cancelAll cancels every task`() {
        var count = 0
        val once = scheduler.run { count++ }
        val delayed = scheduler.runLaterAsync(3) { count++ }
        val repeating = scheduler.runRepeating(1, 1) { count++ }

        scheduler.cancelAll()
        scheduler.tick(5)

        assertTrue(listOf(once, delayed, repeating).all { it.isCancelled })
        assertEquals(0, count)
        assertTrue(scheduler.pendingTasks.isEmpty())
        assertEquals(listOf<LuxTask>(once, delayed, repeating), scheduler.tasks)
    }

    @Test
    fun `a repeating task runs after its delay and then once per period`() {
        val ticks = mutableListOf<Long>()
        scheduler.runRepeating(3, 2) { ticks += scheduler.currentTick }
        scheduler.runRepeating(0, 0) { }

        scheduler.tick(8)

        assertEquals(listOf(3L, 5L, 7L), ticks)
        assertEquals(listOf(2L, 1L), scheduler.tasks.map { it.period })
        assertEquals(listOf(3, 8), scheduler.tasks.map { it.runCount })
    }

    @Test
    fun `a task can cancel itself`() {
        lateinit var task: LuxTask
        task = scheduler.runRepeating(1, 1) { task.cancel() }

        scheduler.tick(5)

        assertEquals(1, scheduler.tasks.single().runCount)
        assertFalse(scheduler.tasks.single().isPending)
    }

    @Test
    fun `a task cancelled by an earlier task of the same tick does not run`() {
        var count = 0
        lateinit var second: LuxTask
        scheduler.run { second.cancel() }
        second = scheduler.run { count++ }

        scheduler.tick()

        assertEquals(0, count)
    }

    @Test
    fun `tasks added during a tick wait for the next one`() {
        var count = 0
        scheduler.run { scheduler.run { count++ } }

        scheduler.tick()
        assertEquals(0, count)

        scheduler.tick()
        assertEquals(1, count)
    }

    @Test
    fun `tasks of one tick run in the order they were added`() {
        val order = mutableListOf<Int>()
        scheduler.runLater(2) { order += 1 }
        scheduler.runRepeating(1, 1) { order += 2 }
        scheduler.tick()
        scheduler.run { order += 3 }
        order.clear()

        scheduler.tick()

        assertEquals(listOf(1, 2, 3), order)
    }

    @Test
    fun `async tasks run on the test thread and are marked`() {
        val threads = mutableListOf<Thread>()
        scheduler.runAsync { threads += Thread.currentThread() }
        scheduler.runLaterAsync(1) { threads += Thread.currentThread() }
        scheduler.runRepeatingAsync(1, 5) { threads += Thread.currentThread() }

        scheduler.tick()

        assertEquals(List(3) { Thread.currentThread() }, threads)
        assertTrue(scheduler.tasks.all { it.isAsync })
    }

    @Test
    fun `a throwing task makes tick throw after the others ran`() {
        var count = 0
        val first = IllegalStateException("first")
        val second = IllegalArgumentException("second")
        val repeating = scheduler.runRepeating(1, 1) { throw first }
        scheduler.run { throw second }
        scheduler.run { count++ }

        val thrown = assertThrows(IllegalStateException::class.java) { scheduler.tick() }

        assertSame(first, thrown)
        assertEquals(listOf(second), thrown.suppressed.toList())
        assertEquals(1, count)
        assertEquals(listOf(repeating), scheduler.pendingTasks)
    }

    @Test
    fun `the same exception from two tasks is thrown as it is`() {
        val shared = IllegalStateException("boom")
        repeat(2) { scheduler.run { throw shared } }

        assertSame(shared, assertThrows(IllegalStateException::class.java) { scheduler.tick() })
    }

    @Test
    fun `a failed assertion in a task fails the test`() {
        val failure = AssertionError("wrong balance")
        scheduler.run { throw failure }

        assertSame(failure, assertThrows(AssertionError::class.java) { scheduler.tick() })
    }

    @Test
    fun `calling tick inside a task is refused`() {
        var count = 0
        scheduler.run { scheduler.tick() }
        assertThrows(IllegalStateException::class.java) { scheduler.tick() }

        scheduler.run { scheduler.await(CompletableFuture<String>()) }
        assertThrows(IllegalStateException::class.java) { scheduler.tick() }

        scheduler.run { count++ }
        scheduler.tick()
        assertEquals(1, count)
    }

    @Test
    fun `tick needs at least one tick`() {
        assertThrows(IllegalArgumentException::class.java) { scheduler.tick(0) }
    }

    @Test
    fun `tasks can be added from other threads`() {
        val runs = AtomicInteger()
        val threads = List(8) {
            thread { repeat(500) { scheduler.run { runs.incrementAndGet() } } }
        }
        while (threads.any { it.isAlive }) scheduler.tick()
        threads.forEach { it.join() }
        scheduler.tick()

        assertEquals(4000, runs.get())
        assertEquals(4000, scheduler.tasks.map { it.id }.distinct().size)
        assertTrue(scheduler.tasks.all { it.runCount == 1 })
    }

    @Test
    fun `tickUntil keeps ticking until the condition holds`() {
        var done = false
        val worker = thread {
            Thread.sleep(50)
            scheduler.run { done = true }
        }

        scheduler.tickUntil { done }

        assertTrue(done)
        worker.join()
        val before = scheduler.currentTick
        scheduler.tickUntil { true }
        assertEquals(before, scheduler.currentTick)
    }

    @Test
    fun `tickUntil gives up after the time limit`() {
        val failure = assertThrows(AssertionError::class.java) { scheduler.tickUntil(50) { false } }

        assertTrue("50 ms" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun `await returns the result of a future finished by a task`() {
        val future = CompletableFuture<String>()
        scheduler.runLater(3) { future.complete("done") }
        assertEquals("done", scheduler.await(future))

        val cause = IllegalStateException("no connection")
        val failed = CompletableFuture<String>()
        scheduler.run { failed.completeExceptionally(cause) }
        assertSame(cause, assertThrows(CompletionException::class.java) { scheduler.await(failed) }.cause)
    }
}
