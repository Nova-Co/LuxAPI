package com.novaco.luxapi.cobblemon.spawning

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.pokemon.Species
import net.minecraft.resources.ResourceLocation
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.never
import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.commons.scheduler.LuxTask
import com.novaco.luxapi.core.server.LuxServerManager
import net.minecraft.SharedConstants
import net.minecraft.core.BlockPos
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.Level
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class SwarmManagerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @AfterEach
    fun cleanUp() {
        PokemonSpecies.reload(emptyMap())
        LuxServerManager.clear()
        LuxAPI.schedulerProvider = {
            throw IllegalStateException("LuxAPI Scheduler Provider has not been initialized!")
        }
    }

    private fun swarm(species: String = "pikachu", radius: Int = 10) = SwarmEvent(
        speciesName = species,
        dimension = Level.OVERWORLD,
        centerPos = BlockPos.ZERO,
        radius = radius,
        expireAt = Long.MAX_VALUE
    )

    private fun tickOnce(server: MinecraftServer, vararg swarms: SwarmEvent) {
        val scheduler = mock<LuxScheduler>()
        whenever(scheduler.runRepeating(any(), any(), any())).thenReturn(mock<LuxTask>())
        LuxAPI.schedulerProvider = { scheduler }
        LuxServerManager.init(server)
        val ids = swarms.map { SwarmManager.startSwarm(it) }
        val tick = argumentCaptor<Runnable>()
        verify(scheduler).runRepeating(any(), any(), tick.capture())
        try {
            tick.firstValue.run()
        } finally {
            ids.forEach { SwarmManager.stopSwarm(it) }
            tick.firstValue.run()
        }
    }

    private fun serverWithGround(block: BlockState): Pair<MinecraftServer, ServerLevel> {
        val level = mock<ServerLevel>()
        whenever(level.getBlockState(any())).thenReturn(block)
        val server = mock<MinecraftServer>()
        whenever(server.getLevel(Level.OVERWORLD)).thenReturn(level)
        return server to level
    }

    @Test
    fun `one failing swarm does not stop the others`() {
        val server = mock<MinecraftServer>()
        whenever(server.getLevel(Level.OVERWORLD)).thenThrow(IllegalStateException("bad swarm"))

        tickOnce(server, swarm(), swarm())

        verify(server, org.mockito.kotlin.atLeast(2)).getLevel(Level.OVERWORLD)
    }

    @Test
    fun `swarm with radius zero spawns at its center`() {
        val (server, level) = serverWithGround(Blocks.AIR.defaultBlockState())

        tickOnce(server, swarm(radius = 0))

        verify(level).getBlockState(BlockPos.ZERO.below())
    }

    @Test
    fun `namespaced species does not throw`() {
        val (server, _) = serverWithGround(Blocks.STONE.defaultBlockState())

        tickOnce(server, swarm(species = "someaddon:foo"))
    }

    @Test
    fun `swarm waits for the server and then spawns on the server thread`() {
        val scheduler = mock<LuxScheduler>()
        whenever(scheduler.runRepeating(any(), any(), any())).thenReturn(mock<LuxTask>())
        whenever(scheduler.runRepeatingAsync(any(), any(), any())).thenThrow(NotImplementedError())
        LuxAPI.schedulerProvider = { scheduler }
        val server = mock<MinecraftServer>()

        val id = SwarmManager.startSwarm(
            SwarmEvent(
                speciesName = "pikachu",
                dimension = Level.OVERWORLD,
                centerPos = BlockPos.ZERO,
                radius = 10,
                expireAt = Long.MAX_VALUE
            )
        )
        val tick = argumentCaptor<Runnable>()
        verify(scheduler).runRepeating(any(), any(), tick.capture())

        tick.firstValue.run()
        LuxServerManager.init(server)
        tick.firstValue.run()

        verify(server).getLevel(Level.OVERWORLD)

        SwarmManager.stopSwarm(id)
        tick.firstValue.run()
    }

    private fun loadSpecies(vararg ids: String) {
        PokemonSpecies.reload(ids.associate { id ->
            val location = ResourceLocation.parse(id)
            val species = mock<Species>()
            whenever(species.resourceIdentifier).thenReturn(location)
            location to species
        })
    }

    private fun installScheduler(): Pair<LuxScheduler, LuxTask> {
        val scheduler = mock<LuxScheduler>()
        val task = mock<LuxTask>()
        whenever(scheduler.runRepeating(any(), any(), any())).thenReturn(task)
        LuxAPI.schedulerProvider = { scheduler }
        return scheduler to task
    }

    @Test
    fun `starting a swarm of an unknown species is rejected`() {
        val (scheduler, _) = installScheduler()
        loadSpecies("cobblemon:pikachu")

        assertThrows<IllegalArgumentException> { SwarmManager.startSwarm(swarm(species = "pikachoo")) }
        assertThrows<IllegalArgumentException> { SwarmManager.startSwarm(swarm(species = "Mr. Mime")) }

        verify(scheduler, never()).runRepeating(any(), any(), any())
    }

    @Test
    fun `a known species is accepted in any case and namespace`() {
        installScheduler()
        loadSpecies("cobblemon:pikachu", "someaddon:foo")

        listOf("Pikachu", "someaddon:foo").forEach { SwarmManager.stopSwarm(SwarmManager.startSwarm(swarm(species = it))) }
    }

    @Test
    fun `a swarm started before the species loaded ends when its species is unknown`() {
        val (scheduler, task) = installScheduler()
        val (server, _) = serverWithGround(Blocks.STONE.defaultBlockState())
        LuxServerManager.init(server)
        SwarmManager.startSwarm(swarm(species = "pikachoo"))
        val tick = argumentCaptor<Runnable>()
        verify(scheduler).runRepeating(any(), any(), tick.capture())

        loadSpecies("cobblemon:pikachu")
        tick.firstValue.run()

        verify(task).cancel()
    }
}
