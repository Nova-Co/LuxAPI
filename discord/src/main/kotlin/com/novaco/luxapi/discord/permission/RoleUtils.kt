package com.novaco.luxapi.discord.permission

import net.dv8tion.jda.api.entities.Guild
import net.dv8tion.jda.api.entities.Member
import net.dv8tion.jda.api.entities.Role
import net.dv8tion.jda.api.requests.RestAction
import org.slf4j.LoggerFactory

/**
 * Role/permission check and mutation helpers over a raw JDA [Member]. No fixed
 * role-to-anything mapping — the caller decides which role id means what.
 */
object RoleUtils {

    private val logger = LoggerFactory.getLogger(RoleUtils::class.java)

    /** Returns whether [member] currently has a role with id [roleId]. */
    fun hasRole(member: Member, roleId: Long): Boolean {
        return member.roles.any { it.idLong == roleId }
    }

    /**
     * Grants the role with id [roleId] to [member]. Fire-and-forget: logs a warning
     * and does nothing if the role isn't visible to this bot, logs an error if the
     * REST call itself fails.
     */
    fun grant(member: Member, roleId: Long) {
        changeRole(member, roleId, "grant", "to") { role -> addRoleToMember(member, role) }
    }

    /**
     * Revokes the role with id [roleId] from [member]. Same fire-and-forget shape as
     * [grant].
     */
    fun revoke(member: Member, roleId: Long) {
        changeRole(member, roleId, "revoke", "from") { role -> removeRoleFromMember(member, role) }
    }

    /** Looks up the role and queues [request]; [verb] and [preposition] only word the log messages. */
    private fun changeRole(
        member: Member,
        roleId: Long,
        verb: String,
        preposition: String,
        request: Guild.(Role) -> RestAction<Void>
    ) {
        val guild = member.guild
        val role = guild.getRoleById(roleId)
        if (role == null) {
            logger.warn("Cannot {} role '{}': not visible in guild '{}'", verb, roleId, guild.id)
            return
        }
        guild.request(role).queue(
            {},
            { throwable ->
                logger.error("Failed to {} role '{}' {} member '{}'", verb, roleId, preposition, member.id, throwable)
            }
        )
    }
}

/**
 * Old name of [RoleUtils].
 */
@Deprecated("Renamed to RoleUtils.", ReplaceWith("RoleUtils", "com.novaco.luxapi.discord.permission.RoleUtils"))
typealias UtilRole = RoleUtils
