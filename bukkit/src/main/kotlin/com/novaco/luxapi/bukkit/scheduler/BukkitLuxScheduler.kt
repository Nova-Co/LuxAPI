package com.novaco.luxapi.bukkit.scheduler

import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.commons.scheduler.LuxTask
import org.bukkit.plugin.Plugin

/**
 * Bukkit implementation of [LuxScheduler].
 * Delegates directly to the server's native [org.bukkit.scheduler.BukkitScheduler]
 * rather than reimplementing a tick loop — Bukkit already exposes exactly this contract.
 *
 * @param plugin The owning plugin instance, required by Bukkit's scheduler API.
 */
class BukkitLuxScheduler(private val plugin: Plugin) : LuxScheduler {

    override fun run(runnable: Runnable): LuxTask {
        val task = plugin.server.scheduler.runTask(plugin, runnable)
        return BukkitLuxTask(task, isAsync = false)
    }

    override fun runAsync(runnable: Runnable): LuxTask {
        val task = plugin.server.scheduler.runTaskAsynchronously(plugin, runnable)
        return BukkitLuxTask(task, isAsync = true)
    }

    override fun runLater(delayTicks: Long, runnable: Runnable): LuxTask {
        val task = plugin.server.scheduler.runTaskLater(plugin, runnable, delayTicks)
        return BukkitLuxTask(task, isAsync = false)
    }

    override fun runLaterAsync(delayTicks: Long, runnable: Runnable): LuxTask {
        val task = plugin.server.scheduler.runTaskLaterAsynchronously(plugin, runnable, delayTicks)
        return BukkitLuxTask(task, isAsync = true)
    }

    override fun runRepeating(delayTicks: Long, periodTicks: Long, runnable: Runnable): LuxTask {
        val task = plugin.server.scheduler.runTaskTimer(plugin, runnable, delayTicks, periodTicks)
        return BukkitLuxTask(task, isAsync = false)
    }

    override fun runRepeatingAsync(delayTicks: Long, periodTicks: Long, runnable: Runnable): LuxTask {
        val task = plugin.server.scheduler.runTaskTimerAsynchronously(plugin, runnable, delayTicks, periodTicks)
        return BukkitLuxTask(task, isAsync = true)
    }

    override fun cancelAll() {
        plugin.server.scheduler.cancelTasks(plugin)
    }
}
