package com.novaco.luxapi.commons.command.injector.impl

import com.novaco.luxapi.commons.player.PlayerManager

/**
 * The names of the online players that start with [partial], ignoring upper and lower case. Null matches everyone.
 */
internal fun PlayerManager.onlineNamesMatching(partial: String?): List<String> =
    getOnlinePlayers().map { it.name }.filter { it.startsWith(partial.orEmpty(), ignoreCase = true) }
