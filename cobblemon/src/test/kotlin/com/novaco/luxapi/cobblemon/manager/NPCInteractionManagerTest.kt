package com.novaco.luxapi.cobblemon.manager

import com.cobblemon.mod.common.platform.events.PlatformEvents
import com.cobblemon.mod.common.platform.events.ServerTickEvent
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class NPCInteractionManagerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Test
    fun `registering twice handles each tick once`() {
        val level = mock<ServerLevel>()
        val server = mock<MinecraftServer>()
        whenever(level.players()).thenReturn(emptyList())
        whenever(server.allLevels).thenReturn(listOf(level))

        NPCInteractionManager.register()
        NPCInteractionManager.register()
        PlatformEvents.SERVER_TICK_POST.post(ServerTickEvent.Post(server))

        verify(level, times(1)).players()
    }
}
