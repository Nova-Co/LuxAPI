package com.novaco.luxapi.core.bossbar

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.testing.ManualScheduler
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerBossEvent
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.world.BossEvent
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.AABB
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.util.UUID

class BossBarManagerTest {

    companion object {
        private val scheduler = ManualScheduler()
        private val previousScheduler = LuxAPI.schedulerProvider

        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            LuxAPI.schedulerProvider = { scheduler }
        }

        @JvmStatic
        @AfterAll
        fun restoreScheduler() {
            scheduler.cancelAll()
            LuxAPI.schedulerProvider = previousScheduler
        }
    }

    private val uuid = UUID.randomUUID()
    private val box = AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0)
    private val level = mock(ServerLevel::class.java)
    private val boss = mock(LivingEntity::class.java)
    private val player = mock(ServerPlayer::class.java)
    private val bar = ServerBossEvent(
        Component.literal("Boss"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS
    )

    @BeforeEach
    fun setUp() {
        player.connection = mock(ServerGamePacketListenerImpl::class.java)
        `when`(boss.uuid).thenReturn(uuid)
        `when`(boss.isAlive).thenReturn(true)
        `when`(boss.health).thenReturn(5f)
        `when`(boss.maxHealth).thenReturn(10f)
        `when`(boss.boundingBox).thenReturn(box)
        `when`(boss.level()).thenReturn(level)
        playersNearby(player)
    }

    @AfterEach
    fun tearDown() = BossBarManager.unregister(uuid)

    private fun playersNearby(vararg players: ServerPlayer) {
        `when`(level.getEntitiesOfClass(ServerPlayer::class.java, box.inflate(50.0))).thenReturn(players.toList())
    }

    @Test
    fun `registered bar is shown to nearby players without any extra call`() {
        BossBarManager.register(boss, bar)

        scheduler.tick()

        assertEquals(listOf(player), bar.players.toList())
        assertEquals(0.5f, bar.progress)
    }

    @Test
    fun `player who leaves the area no longer sees the bar`() {
        BossBarManager.register(boss, bar)
        scheduler.tick()
        assertEquals(listOf(player), bar.players.toList())
        playersNearby()

        scheduler.tick()

        assertTrue(bar.players.isEmpty())
    }

    @Test
    fun `new bar for the same boss replaces the old one on the screen`() {
        BossBarManager.register(boss, bar)
        scheduler.tick()
        val newBar = ServerBossEvent(
            Component.literal("New"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS
        )

        BossBarManager.register(boss, newBar)
        scheduler.tick()

        assertTrue(bar.players.isEmpty())
        assertEquals(listOf(player), newBar.players.toList())
    }

    @Test
    fun `bars keep working after all tasks were cancelled`() {
        BossBarManager.register(boss, bar)
        scheduler.cancelAll()

        BossBarManager.register(boss, bar)
        scheduler.tick()

        assertEquals(listOf(player), bar.players.toList())
    }
}
