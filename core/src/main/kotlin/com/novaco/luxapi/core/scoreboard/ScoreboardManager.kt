package com.novaco.luxapi.core.scoreboard

import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Global manager for custom virtual scoreboards.
 */
object ScoreboardManager {

    private val activeScoreboards = ConcurrentHashMap<String, LuxScoreboard>()

    /**
     * Creates a new virtual scoreboard or retrieves an existing one by ID.
     */
    fun createScoreboard(id: String, title: Component): LuxScoreboard {
        return activeScoreboards.getOrPut(id) { LuxScoreboard(id, title) }
    }

    /**
     * Retrieves an active scoreboard.
     */
    fun getScoreboard(id: String): LuxScoreboard? {
        return activeScoreboards[id]
    }

    /**
     * Destroys a scoreboard, instantly removing it from all viewers' screens.
     */
    fun destroyScoreboard(id: String, playersProvider: (UUID) -> ServerPlayer?) {
        val scoreboard = activeScoreboards.remove(id)
        scoreboard?.destroy(playersProvider)
    }
}
