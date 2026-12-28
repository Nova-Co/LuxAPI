package com.novaco.luxapi.cobblemon.ai.tasks

import com.cobblemon.mod.common.CobblemonMemories
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.CobblemonAttackTargetData
import com.cobblemon.mod.common.api.ai.config.task.SingleTaskConfig
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asMostSpecificMoLangValue
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.mainThreadRuntime
import com.cobblemon.mod.common.util.resolveBoolean
import com.cobblemon.mod.common.util.withQueryValue
import com.novaco.luxapi.cobblemon.ai.event.LuxAIEventListener
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.behavior.BehaviorControl
import net.minecraft.world.entity.ai.behavior.BlockPosTracker
import net.minecraft.world.entity.ai.behavior.declarative.BehaviorBuilder
import net.minecraft.world.entity.ai.behavior.declarative.Trigger
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.ai.sensing.SensorType

/**
 * A specialized wrapper providing continuous waypoint patrolling for guardian or wild Pokemon.
 * Switches seamlessly to target acquisition when an eligible entity enters its detection range.
 *
 * @param waypoints The positions to walk between, in order.
 * @param targetCondition A MoLang expression that decides which entities are targeted. `q.entity` is
 * the entity being checked.
 * @param scanRange The distance in blocks at which a target is noticed.
 * @param movementSpeed The walking speed between waypoints.
 */
class PatrolTaskWrapper(
    private val waypoints: List<BlockPos>,
    private val targetCondition: String = "true",
    private val scanRange: Float = 16.0f,
    private val movementSpeed: Float = 0.4f
) : SingleTaskConfig {

    override fun getVariables(entity: LivingEntity, context: BehaviourConfigurationContext) = emptyList<MoLangConfigVariable>()

    override fun createTask(entity: LivingEntity, context: BehaviourConfigurationContext): BehaviorControl<in LivingEntity>? {
        context.addMemories(
            MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES,
            MemoryModuleType.ATTACK_TARGET,
            MemoryModuleType.WALK_TARGET,
            MemoryModuleType.LOOK_TARGET,
            CobblemonMemories.ATTACK_TARGET_DATA
        )
        context.addSensors(SensorType.NEAREST_LIVING_ENTITIES)

        val condition = targetCondition.asExpression()
        var currentWaypointIndex = 0

        return BehaviorBuilder.create { instance ->
            instance.group(
                instance.present(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES),
                instance.registered(MemoryModuleType.ATTACK_TARGET),
                instance.registered(MemoryModuleType.WALK_TARGET),
                instance.registered(MemoryModuleType.LOOK_TARGET)
            ).apply(instance) { entities, attackTarget, walkTarget, lookTarget ->
                Trigger { world, mob, gameTime ->
                    // 1. Scan for threat targets first
                    val threat = instance.get(entities).findClosest {
                        if (mob.distanceTo(it) > scanRange) return@findClosest false
                        mainThreadRuntime.withQueryValue("entity", it.asMostSpecificMoLangValue())
                        mainThreadRuntime.resolveBoolean(condition)
                    }.orElse(null)

                    if (threat != null) {
                        if (instance.tryGet(attackTarget).orElse(null) === threat) return@Trigger true

                        mob.brain.setMemory(
                            CobblemonMemories.ATTACK_TARGET_DATA,
                            CobblemonAttackTargetData(condition, -1, {})
                        )

                        attackTarget.set(threat)
                        LuxAIEventListener.postTargetAcquired(mob, threat)
                        return@Trigger true
                    }

                    // 2. Resume patrol routing if no threats detected
                    if (waypoints.isEmpty()) return@Trigger false

                    val activeGoal = waypoints[currentWaypointIndex]
                    if (mob.blockPosition().closerThan(activeGoal, 2.0)) {
                        currentWaypointIndex = (currentWaypointIndex + 1) % waypoints.size
                    }

                    val nextPos = waypoints[currentWaypointIndex]

                    // Directly utilize Vanilla Minecraft Behavior structures for guaranteed classpath matching
                    walkTarget.set(WalkTarget(nextPos, movementSpeed, 1))
                    lookTarget.set(BlockPosTracker(nextPos))
                    return@Trigger true
                }
            }
        }
    }
}