package com.novaco.luxapi.commons.type

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ExpiringSetTest {

    @Test
    fun `test set entry is active and reports remaining time`() {
        val set = ExpiringSet<String>()
        set.set("a", 5000L)

        assertTrue(set.isActive("a"))
        assertTrue(set.remainingMillis("a") > 0)
    }

    @Test
    fun `test entry expires after its duration elapses`() {
        val set = ExpiringSet<String>()
        set.set("a", 20L)

        Thread.sleep(30)

        assertFalse(set.isActive("a"))
        assertEquals(0L, set.remainingMillis("a"))
    }

    @Test
    fun `test clear removes an entry immediately`() {
        val set = ExpiringSet<String>()
        set.set("a", 10000L)
        assertTrue(set.isActive("a"))

        set.clear("a")

        assertFalse(set.isActive("a"))
    }

    @Test
    fun `test cleanUp drops only expired entries`() {
        val set = ExpiringSet<String>()
        set.set("expired", 10L)
        set.set("active", 10000L)

        Thread.sleep(20)
        set.cleanUp()

        assertFalse(set.isActive("expired"))
        assertTrue(set.isActive("active"))
    }

    @Test
    fun `test unknown key is inactive with zero remaining time`() {
        val set = ExpiringSet<String>()

        assertFalse(set.isActive("missing"))
        assertEquals(0L, set.remainingMillis("missing"))
    }
}
