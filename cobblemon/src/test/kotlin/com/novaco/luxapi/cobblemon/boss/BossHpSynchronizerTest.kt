package com.novaco.luxapi.cobblemon.boss

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.boss.phase.BossPhase
import com.novaco.luxapi.cobblemon.boss.phase.BossPhaseManager
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.world.entity.Entity
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.util.UUID

class BossHpSynchronizerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val bossUuid = UUID.randomUUID()
    private val boss = mock<PokemonEntity>()
    private var phasesRun = 0

    @BeforeEach
    fun bindBoss() {
        whenever(boss.uuid).thenReturn(bossUuid)
        BossPhaseManager.registerPhases(bossUuid, listOf(BossPhase(0.5f, { phasesRun++ })))
        BossHpSynchronizer.bindToBossBar(boss)
    }

    @AfterEach
    fun forgetBoss() {
        BossHpSynchronizer.unbind(bossUuid)
        BossPhaseManager.unregister(bossUuid)
    }

    private fun remove(reason: Entity.RemovalReason) {
        whenever(boss.isAlive).thenReturn(false)
        whenever(boss.isRemoved).thenReturn(true)
        whenever(boss.removalReason).thenReturn(reason)
        BossHpSynchronizer.tick()
    }

    @Test
    fun `despawned boss no longer has phases`() {
        remove(Entity.RemovalReason.DISCARDED)

        BossPhaseManager.evaluatePhases(boss, 0f)

        assertEquals(0, phasesRun)
    }

    @Test
    fun `boss in an unloaded chunk keeps its phases`() {
        remove(Entity.RemovalReason.UNLOADED_TO_CHUNK)

        BossPhaseManager.evaluatePhases(boss, 0f)

        assertEquals(1, phasesRun)
    }
}
