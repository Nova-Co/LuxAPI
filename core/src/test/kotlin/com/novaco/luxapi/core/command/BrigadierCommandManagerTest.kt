package com.novaco.luxapi.core.command

import com.mojang.brigadier.CommandDispatcher
import com.novaco.luxapi.commons.command.annotation.Arg
import com.novaco.luxapi.commons.command.annotation.Command
import com.novaco.luxapi.commons.command.annotation.SubCommand
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.player.LuxPlayer
import net.minecraft.SharedConstants
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.players.PlayerList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class BrigadierCommandManagerTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @Command(name = "Warp", aliases = ["w", "W"])
    class WarpCommand {
        val calls = mutableListOf<Pair<CommandSender, List<Any>>>()

        @SubCommand("go", permission = "warp.go")
        fun go(
            sender: CommandSender,
            @Arg("place", suggestions = ["spawn", "spider cave", "mine"]) place: String,
            @Arg("times", default = "1") times: Int
        ) {
            calls.add(sender to listOf(place, times))
        }

        @SubCommand("set", permission = "warp.set")
        fun set(sender: CommandSender, @Arg("place") place: String) {
            calls.add(sender to listOf(place))
        }
    }

    private val nodes = mutableSetOf("warp.go")
    private val luxPlayer: LuxPlayer = mock(LuxPlayer::class.java).also { player ->
        `when`(player.hasPermission(anyString())).thenAnswer { it.getArgument<String>(0) in nodes }
    }
    private val playerSource: CommandSourceStack = mock(CommandSourceStack::class.java).also {
        `when`(it.isPlayer).thenReturn(true)
        `when`(it.playerOrException).thenReturn(mock(ServerPlayer::class.java))
    }
    private val console: CommandSourceStack = mock(CommandSourceStack::class.java).also {
        `when`(it.hasPermission(2)).thenReturn(true)
    }

    private val manager = object : BrigadierCommandManager() {
        override fun wrapPlayer(player: ServerPlayer): LuxPlayer = luxPlayer
    }
    private val command = WarpCommand()
    private val dispatcher = CommandDispatcher<CommandSourceStack>()

    init {
        manager.setDispatcher(dispatcher)
        manager.register(command)
    }

    private fun complete(input: String, source: CommandSourceStack = playerSource): List<String> =
        dispatcher.getCompletionSuggestions(dispatcher.parse(input, source)).get().list.map { it.apply(input) }

    @Test
    fun `runs by name and alias in lower case`() {
        dispatcher.execute("warp go mine 2", playerSource)
        dispatcher.execute("w go   mine", playerSource)

        assertEquals(listOf(listOf("mine", 2), listOf("mine", 1)), command.calls.map { it.second })
        assertSame(luxPlayer, command.calls.first().first)
    }

    @Test
    fun `reads a quoted argument`() {
        dispatcher.execute("warp go \"spider cave\" 3", playerSource)

        assertEquals(listOf("spider cave", 3), command.calls.single().second)
    }

    @Test
    fun `hides the command from a sender without any of its permissions`() {
        val root = dispatcher.root.getChild("warp")
        assertTrue(root.canUse(playerSource))
        assertTrue(root.canUse(console))

        nodes.clear()
        assertFalse(root.canUse(playerSource))
        assertFalse(dispatcher.root.getChild("w").canUse(playerSource))
    }

    @Test
    fun `suggests only the sub-commands the sender may use`() {
        assertEquals(listOf("warp go"), complete("warp "))
        assertEquals(listOf("warp go", "warp set"), complete("warp ", console))
    }

    @Test
    fun `a suggestion replaces only the last word`() {
        assertEquals(setOf("warp go spawn", "warp go \"spider cave\""), complete("warp go sp").toSet())
        assertEquals(listOf("warp go mine"), complete("warp go mi"))
        assertEquals(listOf("warp go   mine"), complete("warp go   mi"))
    }

    @Test
    fun `completes inside open quotes without repeating the typed part`() {
        assertEquals(listOf("warp go \"spider cave\""), complete("warp go \"spi"))
        assertEquals(listOf("warp go \"spider cave\""), complete("warp go \"spider ca"))
        assertEquals(listOf("warp go \"spider cave\""), complete("warp go \"spider "))
    }

    @Test
    fun `adds every command to a new dispatcher`() {
        val reloaded = CommandDispatcher<CommandSourceStack>()
        manager.setDispatcher(reloaded)

        assertNotNull(reloaded.root.getChild("warp"))
        assertNotNull(reloaded.root.getChild("w"))
        assertEquals(2, reloaded.root.children.size)
    }

    @Test
    fun `reads a server player by name or as the sender`() {
        val steve = mock(ServerPlayer::class.java)
        val players = mock(PlayerList::class.java)
        val server = mock(MinecraftServer::class.java)
        `when`(server.playerList).thenReturn(players)
        `when`(players.players).thenReturn(listOf(steve))
        `when`(players.getPlayerByName("Steve")).thenReturn(steve)
        `when`(steve.scoreboardName).thenReturn("Steve")
        `when`(luxPlayer.parent).thenReturn(steve)
        val injector = ServerPlayerInjector(server)

        assertSame(steve, injector.instantiate(luxPlayer, arrayOf("Steve"), 0))
        assertSame(steve, injector.instantiate(luxPlayer, arrayOf("@s"), 0))
        assertNull(injector.instantiate(luxPlayer, emptyArray(), 0))
        assertThrows(CommandParseException::class.java) { injector.instantiate(luxPlayer, arrayOf("Alex"), 0) }
        assertThrows(CommandParseException::class.java) {
            injector.instantiate(MinecraftCommandSender(console), arrayOf("@s"), 0)
        }
        assertEquals(listOf("Steve"), injector.getSuggestions(luxPlayer, arrayOf("st"), 0))
        assertEquals(emptyList<String>(), injector.getSuggestions(luxPlayer, arrayOf("al"), 0))
    }
}
