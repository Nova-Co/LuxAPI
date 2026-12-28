package com.novaco.luxapi.cobblemon.ai.tasks

import com.cobblemon.mod.common.CobblemonMemories
import com.cobblemon.mod.common.api.molang.ObjectValue
import com.bedrockk.molang.runtime.value.DoubleValue
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.serialization.Dynamic
import com.novaco.luxapi.cobblemon.ai.event.LuxAIEventListener
import net.minecraft.nbt.NbtOps
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.Brain
import net.minecraft.world.entity.ai.behavior.BehaviorControl
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities
import net.minecraft.world.entity.ai.sensing.Sensor
import net.minecraft.world.entity.ai.sensing.SensorType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever
import java.util.Optional
import java.util.function.Predicate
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

    private val mob = mock<PokemonEntity>()
    private val visible = mutableListOf<LivingEntity>()
    private val acquired = mutableListOf<LivingEntity>()
    private val brain: Brain<PokemonEntity> = Brain.provider<PokemonEntity>(
        listOf(
            MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES,
            MemoryModuleType.ATTACK_TARGET,
            MemoryModuleType.WALK_TARGET,
            MemoryModuleType.LOOK_TARGET,
            CobblemonMemories.ATTACK_TARGET_DATA
        ),
        emptyList<SensorType<out Sensor<in PokemonEntity>>>()
    ).makeBrain(Dynamic(NbtOps.INSTANCE))

    private fun target(wanted: Boolean): PokemonEntity {
        val target = mock<PokemonEntity>()
        val struct = ObjectValue(target)
        struct.addFunction("wanted") { DoubleValue(wanted) }
        whenever(target.struct).thenReturn(struct)
        return target
    }

    @Suppress("UNCHECKED_CAST")
    private fun patrol(condition: String): () -> Unit {
        val nearest = mock<NearestVisibleLivingEntities>()
        whenever(nearest.findClosest(any())).thenAnswer { call ->
            val predicate = call.getArgument<Predicate<LivingEntity>>(0)
            Optional.ofNullable(visible.firstOrNull { predicate.test(it) })
        }
        whenever(mob.brain).thenReturn(brain as Brain<PokemonEntity>)
        brain.setMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES, nearest)
        LuxAIEventListener.subscribeToTarget { if (it.entity === mob) acquired.add(it.target) }
        val task = PatrolTaskWrapper(emptyList(), condition).createTask(mob, mock()) as BehaviorControl<LivingEntity>
        val level = mock<ServerLevel>()
        return { task.tryStart(level, mob, 0L) }
    }

    @Test
    fun `only an entity that meets the condition is targeted`() {
        val wanted = target(wanted = true)
        visible += listOf(target(wanted = false), wanted)

        patrol("q.entity.wanted")()

        assertEquals(wanted, brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null))
        assertEquals(listOf<LivingEntity>(wanted), acquired)
    }

    @Test
    fun `an entity that does not meet the condition is ignored`() {
        visible += target(wanted = false)

        patrol("q.entity.wanted")()

        assertTrue(brain.getMemory(MemoryModuleType.ATTACK_TARGET).isEmpty)
        assertTrue(acquired.isEmpty())
    }

    @Test
    fun `the target event fires once for each new target`() {
        val first = target(wanted = true)
        val second = target(wanted = true)
        visible += first
        val run = patrol("true")

        run()
        run()
        visible[0] = second
        run()
        run()

        assertEquals(listOf<LivingEntity>(first, second), acquired)
    }
}
