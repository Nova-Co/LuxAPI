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
     * Returns the scoreboard with this [id], or creates it with [title]. An existing scoreboard keeps its title.
     */
    fun getOrCreateScoreboard(id: String, title: Component): LuxScoreboard {
        return activeScoreboards.getOrPut(id) { LuxScoreboard(id, title) }
    }

    /**
     * Old name of [getOrCreateScoreboard].
     */
    @Deprecated("Renamed, because it returns an existing scoreboard too.", ReplaceWith("getOrCreateScoreboard(id, title)"))
    fun createScoreboard(id: String, title: Component): LuxScoreboard = getOrCreateScoreboard(id, title)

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
