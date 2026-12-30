package com.novaco.luxapi.commons.player

import java.util.UUID

/**
 * Resolves name/UUID pairs for players who are not currently online.
 *
 * [PlayerManager] only ever knows about players who are currently connected.
 * This service is the commons-level extension point for resolving a name to a UUID
 * (and back) regardless of online status, so commands like `/pay <offline player>`
 * can target someone who isn't on the server right now.
 *
 * The default [InMemoryPlayerLookupService] only remembers players who joined since this
 * process started. To find players after a restart too, register an implementation that
 * stores them with [com.novaco.luxapi.commons.service.ServiceManager]. It replaces the default,
 * and joins and commands use it from then on.
 */
interface PlayerLookupService {

    /**
     * Resolves a player's UUID from their (case-insensitive) name, if known.
     */
    fun resolveUuid(name: String): UUID?

    /**
     * Resolves a player's most recently seen name from their UUID, if known.
     */
    fun resolveName(uuid: UUID): String?

    /**
     * Records a name/UUID pair as seen, so future offline lookups can find the player. LuxAPI
     * calls this for every join and for every player named in a command, usually on the server
     * thread, so an implementation that stores to disk should do that in the background.
     */
    fun record(uuid: UUID, name: String)
}
