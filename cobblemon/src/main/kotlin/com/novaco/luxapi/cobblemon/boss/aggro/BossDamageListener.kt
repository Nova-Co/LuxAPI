package com.novaco.luxapi.cobblemon.boss.aggro

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.novaco.luxapi.cobblemon.boss.minion.BossMinionManager
import com.novaco.luxapi.cobblemon.hooks.runIsolated
import com.novaco.luxapi.cobblemon.util.LuxTags
import com.novaco.luxapi.cobblemon.util.isLuxBoss
import com.novaco.luxapi.core.scoreboard.ScoreboardManager
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.projectile.Projectile

/**
 * Listens for damage events, specifically tracking damage dealt to boss entities.
 * It updates aggro tables and associated visual elements like scoreboards in real-time.
 * Note: This is a common API. Platform-specific event listeners (e.g., Fabric/NeoForge)
 * must call the [processDamage] method when a LivingDamage event occurs.
 */
object BossDamageListener {

    private const val MAX_SIDEBAR_LINES = 15

    /**
     * How many players the damage scoreboard of a boss shows, from 0 to 15. The default is 5.
     * Set it when your mod starts: lines that are already on a scoreboard are not removed.
     *
     * The scoreboard is one you create with `ScoreboardManager.getOrCreateScoreboard("raid_<boss UUID>", title)`.
     *
     * @throws IllegalArgumentException if the value is not from 0 to 15.
     */
    @Volatile
    var scoreboardLines: Int = 5
        set(value) {
            require(value in 0..MAX_SIDEBAR_LINES) { "scoreboardLines must be from 0 to $MAX_SIDEBAR_LINES, but was $value" }
            field = value
        }

    /**
     * Builds the text of each line on the damage scoreboard of a boss, for every boss and every mod on the server.
     * If it throws, the error is logged and the scoreboard keeps its old lines.
     */
    @Volatile
    var scoreboardLineFormat: BossScoreboardLineFormat = BossScoreboardLineFormat { _, rank, playerName, damage ->
        "§e$rank. ${playerName ?: "Unknown"} - ${damage.toInt()} DMG"
    }

    /**
     * Processes incoming damage events. This is the main entry point for platform-specific listeners.
     * It filters for damage dealt to boss entities and identifies the responsible attacker.
     *
     * @param entity The entity receiving damage.
     * @param sourceEntity The direct entity that is the source of the damage (e.g. a projectile, not its shooter).
     * @param amount The amount of damage dealt.
     */
    fun processDamage(entity: LivingEntity, sourceEntity: Entity?, amount: Float) {
        if (entity !is PokemonEntity) return
        if (!entity.isLuxBoss()) return

        val attacker = resolveAttacker(sourceEntity) ?: return

        recordDamage(entity, attacker, amount.toDouble())
    }

    /**
     * Records the damage dealt by an attacker to a boss, updating the aggro system and scoreboard.
     * It also triggers a re-evaluation of minion targets based on the new aggro levels.
     *
     * @param bossEntity The boss Pokemon entity that received damage.
     * @param attacker The player who dealt the damage.
     * @param damageAmount The amount of damage dealt.
     */
    internal fun recordDamage(bossEntity: PokemonEntity, attacker: ServerPlayer, damageAmount: Double) {
        // Update internal aggro database
        BossAggroManager.addDamage(bossEntity, attacker, damageAmount)

        // Trigger real-time scoreboard update
        updateScoreboard(bossEntity)

        // (Optional) Force minions to re-evaluate their targets if aggro shifts significantly
        BossMinionManager.updateMinionTargets(bossEntity)
    }

    /**
     * Updates the dynamic scoreboard to reflect the current top damagers.
     * It fetches the latest damage data and shows [scoreboardLines] players, using [scoreboardLineFormat].
     *
     * @param bossEntity The boss Pokemon entity associated with the scoreboard.
     */
    private fun updateScoreboard(bossEntity: PokemonEntity) {
        val server = bossEntity.server ?: return
        val raidBoard = ScoreboardManager.getScoreboard(LuxTags.raidScoreboardId(bossEntity.uuid)) ?: return

        val topDamagers = BossAggroManager.getTopDamagers(bossEntity)

        // Display top DPS on the sidebar (the highest index is at the top)
        val lineCount = scoreboardLines
        runIsolated("boss scoreboard line format") {
            val lines = topDamagers.take(lineCount).mapIndexed { index, (playerId, damage) ->
                scoreboardLineFormat.format(bossEntity, index + 1, server.playerList.getPlayer(playerId)?.name?.string, damage)
            }
            lines.forEachIndexed { index, text ->
                raidBoard.setLine(lineCount - index, text) { uuid -> server.playerList.getPlayer(uuid) }
            }
        }
    }

    /**
     * Resolves the actual player attacker from a damage source.
     * This handles cases where the damage comes from a projectile or a player's Pokemon.
     *
     * @param sourceEntity The direct source of the damage (e.g., player, projectile, Pokemon).
     * @return The ServerPlayer who is the ultimate source of the damage, or null if not determinable.
     */
    private fun resolveAttacker(sourceEntity: Entity?): ServerPlayer? {
        if (sourceEntity is ServerPlayer) return sourceEntity

        if (sourceEntity is Projectile) {
            val owner = sourceEntity.owner
            if (owner is ServerPlayer) return owner
        }

        if (sourceEntity is PokemonEntity) {
            return sourceEntity.pokemon.getOwnerPlayer()
        }

        return null
    }
}