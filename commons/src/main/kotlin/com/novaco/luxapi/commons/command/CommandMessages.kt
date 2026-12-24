package com.novaco.luxapi.commons.command

import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.i18n.LanguageManager
import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * Texts the command system shows to senders. Servers can replace each one through the language
 * files, under keys starting with `luxapi.command.`:
 *
 * - Permission and sender: `no_permission`, `no_subcommand_permission`, `players_only`,
 *   `wrong_sender`
 * - Help: `usage` (`{usage}`), `subcommands`, `subcommand` (`{usage}`), `subcommand_described`
 *   (`{usage}`, `{description}`), `unknown_subcommand` (`{input}`)
 * - Arguments: `too_many_arguments`, `missing_argument` (`{name}`), `invalid_argument` (`{name}`,
 *   `{value}`), `missing_text`, `missing_number`, `invalid_number` (`{value}`), `invalid_choice`
 *   (`{value}`, `{choices}`)
 * - Players: `missing_player`, `player_not_found` (`{player}`), `player_never_joined` (`{player}`),
 *   `self_needs_player`
 * - Bukkit: `missing_world`, `world_not_found` (`{world}`), `missing_material`,
 *   `material_not_found` (`{material}`)
 * - Failures: `internal_error`, `unexpected_error`
 */
object CommandMessages {

    /**
     * Returns the text for [key] in the sender's language.
     *
     * @param sender The sender who will read the text.
     * @param key The part of the language key after `luxapi.command.`.
     * @param default The text used when no language file has the key.
     * @param params Values that replace `{name}` in the text. They are inserted as typed, so
     * placeholders inside them are not resolved.
     * @return The text, ready to send.
     */
    fun get(sender: CommandSender, key: String, default: String, params: Map<String, String> = emptyMap()): String {
        val text = LanguageManager.getTranslation(sender as? LuxPlayer, "luxapi.command.$key", default)
        return params.entries.fold(text) { current, (name, value) -> current.replace("{$name}", value) }
    }
}
