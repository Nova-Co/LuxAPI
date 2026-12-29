package com.novaco.luxapi.core.server

import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.Difficulty

/**
 * Utility for reading/setting a level's time and weather, and the server's difficulty.
 */
object WorldStateUtils {

    /** Returns the time of day of [level] in ticks, counted over all days. */
    @Deprecated(
        "Only calls ServerLevel.getDayTime. Call it directly.",
        ReplaceWith("level.dayTime")
    )
    fun getTime(level: ServerLevel): Long = level.dayTime

    /** Sets the time of day of [level] to [ticks]. */
    @Deprecated(
        "Only calls ServerLevel.setDayTime. Call it directly.",
        ReplaceWith("level.dayTime = ticks")
    )
    fun setTime(level: ServerLevel, ticks: Long) {
        level.dayTime = ticks
    }

    /**
     * Sets weather state directly. [clearDuration]/[weatherDuration] are in ticks;
     * [isRaining]/[isThundering] set the active state for that duration.
     */
    @Deprecated(
        "Only calls ServerLevel.setWeatherParameters. Call it directly.",
        ReplaceWith("level.setWeatherParameters(clearDuration, weatherDuration, isRaining, isThundering)")
    )
    fun setWeather(level: ServerLevel, clearDuration: Int, weatherDuration: Int, isRaining: Boolean, isThundering: Boolean) {
        level.setWeatherParameters(clearDuration, weatherDuration, isRaining, isThundering)
    }

    /** Sets the difficulty of [server]. A difficulty that is already locked only changes when [locked] is true. */
    @Deprecated(
        "Only calls MinecraftServer.setDifficulty. Call it directly.",
        ReplaceWith("server.setDifficulty(difficulty, locked)")
    )
    fun setDifficulty(server: MinecraftServer, difficulty: Difficulty, locked: Boolean = false) {
        server.setDifficulty(difficulty, locked)
    }
}
