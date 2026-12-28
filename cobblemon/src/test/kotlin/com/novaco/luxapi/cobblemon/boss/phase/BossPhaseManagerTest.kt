package com.novaco.luxapi.cobblemon.boss.phase

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.boss.event.BossHooks
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.IOException
import java.util.UUID

class BossPhaseManagerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val bossId = UUID.randomUUID()

    @AfterEach
    fun tearDown() = BossPhaseManager.unregister(bossId)

    @Test
    fun `a phase that throws still reports its change and runs the next phase`() {
        val boss = mock<PokemonEntity>()
        whenever(boss.uuid).thenReturn(bossId)
        val reported = mutableListOf<Float>()
        BossHooks.onPhaseChanged { if (it.bossEntity === boss) reported.add(it.healthThreshold) }
        BossPhaseManager.registerPhases(
            bossId,
            listOf(
                BossPhase(0.75f, { throw IllegalStateException("broken phase") }),
                BossPhase(0.5f, { throw IOException("broken phase") }),
                BossPhase(0.25f, {})
            )
        )

        BossPhaseManager.evaluatePhases(boss, 0.1f)

        assertEquals(listOf(0.75f, 0.5f, 0.25f), reported)
    }
}
