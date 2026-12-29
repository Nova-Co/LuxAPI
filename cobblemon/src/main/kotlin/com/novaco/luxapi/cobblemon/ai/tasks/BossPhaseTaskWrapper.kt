package com.novaco.luxapi.cobblemon.ai.tasks

import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.config.task.SingleTaskConfig
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.entity.ai.MoveToAttackTargetTask
import com.cobblemon.mod.common.entity.npc.ai.MeleeAttackTask
import com.cobblemon.mod.common.util.asExpression
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.behavior.BehaviorControl
import net.minecraft.world.entity.ai.behavior.OneShot
import net.minecraft.world.entity.ai.behavior.declarative.BehaviorBuilder
import net.minecraft.world.entity.ai.behavior.declarative.Trigger
import net.minecraft.world.entity.ai.memory.MemoryModuleType

/**
 * A dynamic boss mechanics wrapper that alternates combat attributes (speed, range, cooldown)
 * based on the target entity's health percentage thresholds.
 */
class BossPhaseTaskWrapper(
    private val healthThreshold: Float = 0.5f,
    private val standardSpeed: Float = 0.5f,
    private val enragedSpeed: Float = 0.75f,
    private val standardCooldown: Int = 30,
    private val enragedCooldown: Int = 15
) : SingleTaskConfig {

    override fun getVariables(entity: LivingEntity, context: BehaviourConfigurationContext) = emptyList<MoLangConfigVariable>()

    override fun createTask(entity: LivingEntity, context: BehaviourConfigurationContext): BehaviorControl<in LivingEntity>? {
        context.addMemories(MemoryModuleType.ATTACK_TARGET, MemoryModuleType.WALK_TARGET, MemoryModuleType.ATTACK_COOLING_DOWN)

        val normalMoveTask = moveTask(standardSpeed, 0)
        val enragedMoveTask = moveTask(enragedSpeed, 0)
        val normalAttackTask = attackTask(0.75f, standardCooldown)
        val enragedAttackTask = attackTask(1.2f, enragedCooldown)

        return BehaviorBuilder.create { instance ->
            instance.group(
                instance.present(MemoryModuleType.ATTACK_TARGET)
            ).apply(instance) { _ ->
                Trigger { world, boss, gameTime ->
                    val healthPercentage = boss.health / boss.maxHealth
                    val isEnraged = healthPercentage <= healthThreshold

                    // Redirect dynamic execution routines inside tick cycles
                    if (isEnraged) {
                        enragedMoveTask.tryStart(world, boss, gameTime)
                        enragedAttackTask.tryStart(world, boss, gameTime)
                    } else {
                        normalMoveTask.tryStart(world, boss, gameTime)
                        normalAttackTask.tryStart(world, boss, gameTime)
                    }
                    return@Trigger true
                }
            }
        }
    }

    /**
     * Creates Cobblemon's task that walks the boss toward its attack target.
     *
     * @param speedMultiplier Movement speed multiplier.
     * @param closeEnoughDistance Distance at which the boss stops approaching.
     */
    @Deprecated(
        "Only calls Cobblemon's MoveToAttackTargetTask.create. Call it directly.",
        ReplaceWith(
            "MoveToAttackTargetTask.create(speedMultiplier.toString().asExpression(), closeEnoughDistance.toString().asExpression())",
            "com.cobblemon.mod.common.entity.ai.MoveToAttackTargetTask",
            "com.cobblemon.mod.common.util.asExpression"
        )
    )
    fun safeCreateMoveTask(speedMultiplier: Float, closeEnoughDistance: Int): Any? =
        moveTask(speedMultiplier, closeEnoughDistance)

    /**
     * Creates Cobblemon's melee attack task.
     *
     * @param range Attack reach.
     * @param cooldownTicks Ticks between attacks.
     */
    @Deprecated(
        "Only calls Cobblemon's MeleeAttackTask.create. Call it directly.",
        ReplaceWith(
            "MeleeAttackTask.create(range.toString().asExpression(), cooldownTicks.toString().asExpression())",
            "com.cobblemon.mod.common.entity.npc.ai.MeleeAttackTask",
            "com.cobblemon.mod.common.util.asExpression"
        )
    )
    fun safeCreateAttackTask(range: Float, cooldownTicks: Int): Any? = attackTask(range, cooldownTicks)

    private fun moveTask(speedMultiplier: Float, closeEnoughDistance: Int): OneShot<LivingEntity> =
        MoveToAttackTargetTask.create(
            speedMultiplier.toString().asExpression(),
            closeEnoughDistance.toString().asExpression()
        )

    private fun attackTask(range: Float, cooldownTicks: Int): OneShot<LivingEntity> =
        MeleeAttackTask.create(range.toString().asExpression(), cooldownTicks.toString().asExpression())
}
