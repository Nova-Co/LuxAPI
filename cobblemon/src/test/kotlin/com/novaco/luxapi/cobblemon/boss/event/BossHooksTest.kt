package com.novaco.luxapi.cobblemon.boss.event

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class BossHooksTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val boss = mock<PokemonEntity>()

    @Test
    fun `each hook stops calling its listener after unsubscribe`() {
        val received = mutableListOf<BossEvent>()
        val events = listOf(BossSpawnEvent(boss), BossPhaseChangeEvent(boss, 0.5f), BossDefeatEvent(boss, emptyList()))
        val subscriptions = listOf(
            BossHooks.onBossSpawned { received.add(it) },
            BossHooks.onPhaseChanged { received.add(it) },
            BossHooks.onBossDefeated { received.add(it) }
        )

        triggerAll(events)
        subscriptions.forEach { it.unsubscribe() }
        triggerAll(events)

        assertEquals(events, received)
    }

    @Test
    fun `listeners run in priority order`() {
        val order = mutableListOf<String>()
        val subscriptions = listOf(
            BossHooks.onBossDefeated { order.add("normal") },
            BossHooks.onBossDefeated(Priority.HIGH) { order.add("high") }
        )

        BossHooks.triggerDefeat(BossDefeatEvent(boss, emptyList()))
        subscriptions.forEach { it.unsubscribe() }

        assertEquals(listOf("high", "normal"), order)
    }

    private fun triggerAll(events: List<BossEvent>) = events.forEach {
        when (it) {
            is BossSpawnEvent -> BossHooks.triggerSpawn(it)
            is BossPhaseChangeEvent -> BossHooks.triggerPhaseChange(it)
            is BossDefeatEvent -> BossHooks.triggerDefeat(it)
        }
    }
}
