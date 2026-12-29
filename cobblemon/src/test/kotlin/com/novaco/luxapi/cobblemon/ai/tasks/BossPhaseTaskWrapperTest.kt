package com.novaco.luxapi.cobblemon.ai.tasks

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

@Suppress("DEPRECATION")
class BossPhaseTaskWrapperTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Test
    fun `creates the move task`() {
        assertNotNull(BossPhaseTaskWrapper().safeCreateMoveTask(0.5f, 0))
    }

    @Test
    fun `creates the attack task`() {
        assertNotNull(BossPhaseTaskWrapper().safeCreateAttackTask(1.2f, 15))
    }
}
