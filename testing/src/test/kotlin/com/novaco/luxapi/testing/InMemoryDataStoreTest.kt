package com.novaco.luxapi.testing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException

class InMemoryDataStoreTest {

    private val store = InMemoryDataStore()

    @Test
    fun `load returns what save stored, and null for nothing`() {
        val saved = store.save("mymod:wallet", "ash", "10")
        val loaded = store.load("mymod:wallet", "ash")

        assertTrue(saved.isDone)
        assertTrue(loaded.isDone)
        assertEquals("10", loaded.join())
        assertNull(store.load("mymod:wallet", "misty").join())
        assertNull(store.load("mymod:quests", "ash").join())
    }

    @Test
    fun `entries is a copy`() {
        store.save("mymod:wallet", "ash", "10")
        val before = store.entries

        store.save("mymod:wallet", "ash", "20")
        store.save("mymod:quests", "ash", "[]")

        assertEquals(mapOf("mymod:wallet" to mapOf("ash" to "10")), before)
        assertEquals(
            mapOf("mymod:wallet" to mapOf("ash" to "20"), "mymod:quests" to mapOf("ash" to "[]")),
            store.entries
        )
    }

    @Test
    fun `failure makes load and save fail and stores nothing`() {
        store.save("mymod:wallet", "ash", "10")
        val outage = IllegalStateException("disk full")
        store.failure = outage

        listOf(store.load("mymod:wallet", "ash"), store.save("mymod:wallet", "ash", "20")).forEach { future: CompletableFuture<*> ->
            assertSame(outage, assertThrows(CompletionException::class.java) { future.join() }.cause)
        }

        store.failure = null
        assertEquals("10", store.load("mymod:wallet", "ash").join())
    }
}
