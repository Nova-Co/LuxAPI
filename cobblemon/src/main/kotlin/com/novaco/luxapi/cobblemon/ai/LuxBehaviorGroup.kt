package com.novaco.luxapi.cobblemon.ai

import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.behavior.BehaviorControl
import net.minecraft.world.entity.schedule.Activity

/**
 * Represents a logical bundle of behavior tasks associated with their execution priorities
 * and target activity states. Used to define custom state routines.
 */
class LuxBehaviorGroup {

    private val taskEntries = mutableListOf<BehaviorEntry>()

    /**
     * One task of a [LuxBehaviorGroup].
     *
     * @property activity The activity during which the task runs.
     * @property priority Minecraft starts the tasks with a lower number first.
     * @property task The task to run.
     */
    data class BehaviorEntry(
        val activity: Activity,
        val priority: Int,
        val task: BehaviorControl<in LivingEntity>
    )

    /**
     * Appends a targeted task into this behavior group configuration pool.
     */
    fun add(activity: Activity, priority: Int, task: BehaviorControl<in LivingEntity>): LuxBehaviorGroup {
        taskEntries.add(BehaviorEntry(activity, priority, task))
        return this
    }

    /**
     * Internal accessor to retrieve all planned behavior modifications.
     */
    fun getEntries(): List<BehaviorEntry> = taskEntries
}