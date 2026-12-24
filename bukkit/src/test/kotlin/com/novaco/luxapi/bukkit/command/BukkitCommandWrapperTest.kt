package com.novaco.luxapi.bukkit.command

import com.novaco.luxapi.bukkit.command.injector.BukkitPlayerInjector
import com.novaco.luxapi.bukkit.player.BukkitLuxPlayer
import com.novaco.luxapi.commons.command.CommandProcessor
import com.novaco.luxapi.commons.command.annotation.Arg
import com.novaco.luxapi.commons.command.annotation.Command
import com.novaco.luxapi.commons.command.annotation.SubCommand
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.player.LuxPlayer
import org.bukkit.command.ConsoleCommandSender
import org.bukkit.entity.Player
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class BukkitCommandWrapperTest {

    @Command(name = "warp", permission = "warp.use")
    class WarpCommand {
        val calls = mutableListOf<Any>()

        @SubCommand("go")
        fun go(player: LuxPlayer, @Arg("place", suggestions = ["spider cave", "mine"]) place: String) {
            calls.add(player.parent)
            calls.add(place)
        }

        @SubCommand("list")
        fun list(sender: CommandSender) {
            calls.add(sender)
        }
    }

    private val command = WarpCommand()
    private val wrapper = BukkitCommandWrapper("warp", "", "/warp", emptyList(), CommandProcessor(command))
    private val player: Player = mock()
    private val console: ConsoleCommandSender = mock()

    init {
        whenever(player.hasPermission("warp.use")).thenReturn(true)
        whenever(console.hasPermission(any<String>())).thenReturn(true)
    }

    @Test
    fun `passes players on as LuxPlayer`() {
        wrapper.execute(player, "warp", arrayOf("go", "", "\"spider", "cave\""))

        assertSame(player, command.calls[0])
        assertEquals("spider cave", command.calls[1])
    }

    @Test
    fun `keeps other senders as BukkitCommandSender`() {
        wrapper.execute(console, "warp", arrayOf("list"))
        assertTrue(command.calls.single() is BukkitCommandSender)

        wrapper.execute(console, "warp", arrayOf("go", "mine"))
        assertEquals(1, command.calls.size)
    }

    @Test
    fun `is hidden without permission`() {
        assertEquals("warp.use", wrapper.permission)
        assertTrue(wrapper.testPermissionSilent(player))

        whenever(player.hasPermission("warp.use")).thenReturn(false)
        assertFalse(wrapper.testPermissionSilent(player))
        assertEquals(emptyList<String>(), wrapper.tabComplete(player, "warp", arrayOf("")))
    }

    @Test
    fun `completes the last word only`() {
        assertEquals(listOf("go", "list"), wrapper.tabComplete(player, "warp", arrayOf("")).sorted())
        assertEquals(listOf("mine"), wrapper.tabComplete(player, "warp", arrayOf("go", "", "m")))
        assertEquals(listOf("cave\""), wrapper.tabComplete(player, "warp", arrayOf("go", "\"spider", "c")))
    }

    @Test
    fun `reads the sender as a Bukkit player`() {
        val injector = BukkitPlayerInjector()

        assertSame(player, injector.instantiate(BukkitLuxPlayer(player), arrayOf("@s"), 0))
        assertThrows(CommandParseException::class.java) {
            injector.instantiate(BukkitCommandSender(console), arrayOf("@s"), 0)
        }
    }
}
