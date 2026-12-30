package com.novaco.luxapi.commons.player

import com.novaco.luxapi.commons.event.Subscribe
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.service.ServiceManager

/**
 * Tells the registered [PlayerLookupService] about every player who joins.
 */
internal object PlayerLookupRecorder {

    /**
     * Records the name and UUID of the player.
     */
    @Subscribe
    fun onPlayerJoin(event: PlayerJoinEvent) {
        ServiceManager.get(PlayerLookupService::class.java)?.record(event.player.uniqueId, event.player.name)
    }
}
