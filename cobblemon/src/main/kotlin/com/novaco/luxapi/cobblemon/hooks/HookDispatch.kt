package com.novaco.luxapi.cobblemon.hooks

import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("LuxAPI Hooks")

/**
 * Runs consumer code. An exception is logged with [description] and goes no further, so it cannot
 * stop other listeners or LuxAPI's own cleanup.
 */
internal inline fun runIsolated(description: String, action: () -> Unit) {
    try {
        action()
    } catch (e: Exception) {
        logHookFailure(description, e)
    }
}

/**
 * Logs an exception thrown by consumer code.
 */
internal fun logHookFailure(description: String, cause: Exception) {
    logger.error("A {} failed", description, cause)
}
