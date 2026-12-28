package com.novaco.luxapi.core.server

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.reflect.Modifier

class LuxServerManagerTest {

    @Test
    fun `the active server is visible to other threads`() {
        val field = LuxServerManager::class.java.getDeclaredField("activeServer")

        assertTrue(Modifier.isVolatile(field.modifiers))
    }
}
