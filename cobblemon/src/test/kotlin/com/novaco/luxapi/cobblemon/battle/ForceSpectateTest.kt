package com.novaco.luxapi.cobblemon.battle

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonImplementation
import com.cobblemon.mod.common.NetworkManager
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.battles.BattleSide
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.net.messages.client.battle.BattleInitializePacket
import com.cobblemon.mod.common.net.messages.client.battle.BattleMessagePacket
import com.cobblemon.mod.common.net.messages.client.battle.BattleMusicPacket
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.SharedConstants
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.isA
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import java.util.UUID

class ForceSpectateTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val theme = ResourceLocation.parse("cobblemon:battle.pvw.default")
    private val network = mock<NetworkManager>()
    private val watcher = serverPlayer()
    private val fighter = serverPlayer()
    private val watchers = mutableSetOf<UUID>()

    @BeforeEach
    fun installNetwork() {
        Cobblemon.implementation = mock<CobblemonImplementation> { on { networkManager } doReturn network }
    }

    private fun serverPlayer(): ServerPlayer = mock { on { uuid } doReturn UUID.randomUUID() }

    private fun lux(player: ServerPlayer): LuxPlayer = mock { on { handle } doReturn player }

    private fun battle(battleTheme: ResourceLocation? = null): PokemonBattle {
        val actor = mock<PlayerBattleActor> { on { this.battleTheme } doReturn battleTheme }
        return mock {
            on { battleId } doReturn UUID.randomUUID()
            on { format } doReturn mock()
            on { side1 } doReturn BattleSide()
            on { side2 } doReturn BattleSide()
            on { chatLog } doReturn mutableListOf()
            on { spectators } doReturn watchers
            on { getActor(fighter) } doReturn actor
        }
    }

    private fun spectate(battles: Map<ServerPlayer, PokemonBattle>, spectator: ServerPlayer = watcher): Boolean =
        mockStatic(BattleRegistry::class.java).use { registry ->
            battles.forEach { (player, battle) ->
                registry.`when`<PokemonBattle?> { BattleRegistry.getBattleByParticipatingPlayer(player) }.thenReturn(battle)
            }
            BattleManager.forceSpectate(lux(spectator), lux(fighter))
        }

    @Test
    fun `opens the battle screen with the messages so far`() {
        assertTrue(spectate(mapOf(fighter to battle())))

        assertEquals(setOf(watcher.uuid), watchers)
        verify(network).sendPacketToPlayer(eq(watcher), isA<BattleInitializePacket>())
        verify(network).sendPacketToPlayer(eq(watcher), isA<BattleMessagePacket>())
        verify(network, never()).sendPacketToPlayer(any(), isA<BattleMusicPacket>())
    }

    @Test
    fun `plays the battle theme of the target`() {
        assertTrue(spectate(mapOf(fighter to battle(theme))))

        verify(network).sendPacketToPlayer(eq(watcher), argThat { this is BattleMusicPacket && music == theme })
    }

    @Test
    fun `refuses a target who is not in a battle`() {
        assertFalse(spectate(emptyMap()))

        verify(network, never()).sendPacketToPlayer(any(), any())
    }

    @Test
    fun `refuses a spectator who is fighting`() {
        assertFalse(spectate(mapOf(fighter to battle(), watcher to battle())))
        assertFalse(spectate(mapOf(fighter to battle()), spectator = fighter))

        assertTrue(watchers.isEmpty())
        verify(network, never()).sendPacketToPlayer(any(), any())
        verify(watcher, never()).sendSystemMessage(any())
    }
}
