package com.novaco.luxapi.commons.event.server

import com.novaco.luxapi.commons.event.LuxEvent

/**
 * Event triggered on the main thread when the server stops: after the last player left on Fabric
 * and NeoForge, right before the owning plugin is disabled on Bukkit.
 *
 * The scheduler no longer ticks, so listeners must finish their work before returning.
 */
class ServerStopEvent : LuxEvent
