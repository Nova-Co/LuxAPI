package com.novaco.luxapi.cobblemon.ai.tasks

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class PatrolTaskWrapperTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Test
    fun `valid target condition creates the task`() {
        assertNotNull(PatrolTaskWrapper(emptyList(), "1 > 0").createTask(mock(), mock()))
    }

    @Test
    fun `invalid target condition fails when the task is created`() {
        assertThrows(Exception::class.java) {
            PatrolTaskWrapper(emptyList(), "((").createTask(mock(), mock())
        }
    }
}
