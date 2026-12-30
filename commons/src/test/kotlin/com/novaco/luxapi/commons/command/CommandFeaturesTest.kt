package com.novaco.luxapi.commons.command

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.command.annotation.Arg
import com.novaco.luxapi.commons.command.annotation.Async
import com.novaco.luxapi.commons.command.annotation.Command
import com.novaco.luxapi.commons.command.annotation.SubCommand
import com.novaco.luxapi.commons.command.annotation.TabComplete
import com.novaco.luxapi.commons.command.exception.CommandParseException
import com.novaco.luxapi.commons.command.injector.InjectorRegistry
import com.novaco.luxapi.commons.command.injector.impl.OfflinePlayerInjector
import com.novaco.luxapi.commons.command.injector.impl.PlayerInjector
import com.novaco.luxapi.commons.command.sender.CommandSender
import com.novaco.luxapi.commons.command.tab.TabHandler
import com.novaco.luxapi.commons.command.tab.TabUtils
import com.novaco.luxapi.commons.i18n.LanguageManager
import com.novaco.luxapi.commons.player.InMemoryPlayerLookupService
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.player.PlayerManager
import com.novaco.luxapi.commons.scheduler.LuxScheduler
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.LuxTestServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.lang.reflect.Proxy
import java.util.UUID

private class RecordingSender(private vararg val nodes: String) : CommandSender {
    val messages = mutableListOf<String>()
    override val name = "Console"
    override val uniqueId: UUID? = null
    override fun sendMessage(message: String) {
        messages += message
    }
    override fun hasPermission(permission: String) = permission in nodes
}

enum class Rarity { COMMON, ULTRA_RARE }

class NullableTarget(val name: String)
class StrictTarget
class BrokenTarget
class Coordinates(val x: Int, val y: Int)

private val calls = mutableListOf<Any?>()

private fun run(command: Any, line: String, sender: CommandSender = RecordingSender(), vararg groups: Any): List<Any?> {
    calls.clear()
    CommandProcessor(command, groups.asList()).process(sender, words(line))
    return calls.toList()
}

private fun words(line: String): Array<String> = line.split(" ").filter { it.isNotEmpty() }.toTypedArray()

private fun messages(command: Any, line: String, vararg nodes: String): List<String> =
    RecordingSender(*nodes).also { run(command, line, it) }.messages

private fun suggest(command: Any, line: String, sender: CommandSender = RecordingSender(), vararg groups: Any): List<String> {
    val args = line.split(" ").toTypedArray()
    return TabUtils.filter(CommandProcessor(command, groups.asList()).getSuggestions(sender, args), args)
}

class CommandFeaturesTest {

    @Command(name = "shop")
    class OnlySubCommands {
        @SubCommand("npc edit", aliases = ["change"], description = "Opens the editor")
        fun edit(sender: CommandSender, @Arg("name") name: String) { calls += "edit:$name" }

        @SubCommand("npc", permission = "shop.npc")
        fun npc(sender: CommandSender) { calls += "npc" }

        @SubCommand("wipe", permission = "shop.wipe")
        fun wipe(sender: CommandSender) { calls += "wipe" }

        @SubCommand("give")
        fun give(sender: CommandSender, @Arg("item") item: String, @Arg("amount", default = "1") amount: Int) {
            calls += item
            calls += amount
        }
    }

    @Test
    fun `a class without a main method registers and lists its sub-commands`() {
        val shown = messages(OnlySubCommands(), "")
        assertEquals("§7Available sub-commands:", shown.first())
        assertTrue(shown.contains("§e/shop give <item> [amount=1]"))
        assertTrue(shown.contains("§e/shop npc edit <name> §7- Opens the editor"))
        assertFalse(shown.any { "wipe" in it })
    }

    @Test
    fun `the longest sub-command path wins and aliases replace the last word`() {
        assertEquals(listOf("edit:Bob"), run(OnlySubCommands(), "npc edit Bob"))
        assertEquals(listOf("edit:Bob"), run(OnlySubCommands(), "NPC Change Bob"))
        assertEquals(listOf("npc"), run(OnlySubCommands(), "npc", RecordingSender("shop.npc")))
        assertEquals(setOf("npc", "npc edit", "npc change", "wipe", "give"), CommandProcessor(OnlySubCommands()).subCommands.keys)
    }

    @Test
    fun `a mistyped sub-command runs nothing and says so`() {
        val sender = RecordingSender("shop.wipe")
        assertTrue(run(OnlySubCommands(), "wpie", sender).isEmpty())
        assertEquals("§cUnknown sub-command 'wpie'.", sender.messages.first())
        assertTrue(sender.messages.contains("§e/shop wipe"))
    }

    @Test
    fun `permissions apply to running, suggestions and visibility`() {
        assertEquals(listOf("§cYou do not have permission for this sub-command."), messages(OnlySubCommands(), "wipe"))
        assertEquals(setOf("npc", "give"), suggest(OnlySubCommands(), "").toSet())
        assertEquals(listOf("wipe"), suggest(OnlySubCommands(), "w", RecordingSender("shop.wipe")))

        val processor = CommandProcessor(Locked())
        assertFalse(processor.canUse(RecordingSender()))
        assertFalse(processor.canUse(RecordingSender("locked")))
        assertTrue(processor.canUse(RecordingSender("locked", "locked.run")))
        assertTrue(processor.getSuggestions(RecordingSender("locked.run"), arrayOf("")).isEmpty())
        assertEquals(listOf("§cYou do not have permission to execute this command."), messages(Locked(), "run", "locked.run"))
        assertEquals(listOf("§cYou do not have permission for this sub-command."), messages(Locked(), "", "locked"))
    }

    @Command(name = "locked", permission = "locked")
    class Locked {
        @SubCommand("run", permission = "locked.run")
        fun execute(sender: CommandSender) { calls += "run" }
    }

    @Test
    fun `defaults, missing and extra arguments`() {
        assertEquals(listOf("stone", 1), run(OnlySubCommands(), "give stone"))
        assertEquals(listOf("stone", 5), run(OnlySubCommands(), "give stone 5"))
        assertEquals(
            listOf("§cError: Missing or invalid argument 'item'.", "§7Usage: /shop give <item> [amount=1]"),
            messages(OnlySubCommands(), "give")
        )
        assertEquals(
            listOf("§cError: Too many arguments.", "§7Usage: /shop give <item> [amount=1]"),
            messages(OnlySubCommands(), "give stone 1 000")
        )
        assertEquals(
            listOf("§cError: 'many' is not a valid number!", "§7Usage: /shop give <item> [amount=1]"),
            messages(OnlySubCommands(), "give stone many")
        )
    }

    @Command(name = "types")
    class Types {
        @SubCommand("all")
        fun all(sender: CommandSender, a: Long, b: Double, c: Float, d: Boolean, e: Rarity) { calls.add(listOf(a, b, c, d, e)) }

        @SubCommand("double")
        fun double(sender: CommandSender, value: Double) { calls += value }
    }

    @Test
    fun `built-in argument types`() {
        assertEquals(
            listOf<Any?>(listOf(5000000000L, 1.5, 2f, true, Rarity.ULTRA_RARE)),
            run(Types(), "all 5000000000 1.5 2 TRUE ultra_rare")
        )
        for (value in listOf("NaN", "Infinity", "1e999", "5d", "x")) {
            assertTrue(run(Types(), "double $value").isEmpty(), value)
        }
        assertEquals("§cError: 'epic' is not one of: common, ultra_rare.", messages(Types(), "all 1 1 1 true epic").first())
        assertEquals(listOf("ultra_rare"), suggest(Types(), "all 1 1 1 true u"))
        assertEquals(listOf("true", "false"), suggest(Types(), "all 1 1 1 "))
        assertEquals("§7Usage: /types all <number> <number> <number> <true|false> <rarity>", messages(Types(), "all").last())
    }

    @Command(name = "say")
    class Quotes {
        @SubCommand("pair")
        fun pair(sender: CommandSender, @Arg("a", suggestions = ["Bob Smith", "Bob Stone", "Ann"]) a: String, @Arg("b", optional = true) b: String?) {
            calls += a
            calls += b
        }

        @SubCommand("all")
        fun all(sender: CommandSender, @Arg("to") to: String, @Arg("text", greedy = true, suggestions = ["hello there"]) text: String) {
            calls += to
            calls += text
        }

        @SubCommand("later")
        fun later(sender: CommandSender, @Arg("text", greedy = true, default = "good bye") text: String) { calls += text }
    }

    @Test
    fun `quotes join words and greedy text stays as typed`() {
        assertEquals(listOf("Bob Smith", null), run(Quotes(), "pair \"Bob Smith\""))
        assertEquals(listOf("Bob Smith", "x"), run(Quotes(), "pair \"Bob Smith\" x"))
        assertEquals(listOf("a", ""), run(Quotes(), "pair \"a\" \"\""))
        assertEquals(listOf("\"Bob", "Smith"), run(Quotes(), "pair \"Bob Smith"))
        assertEquals(listOf("Bob Smith", "say \"hi\" now"), run(Quotes(), "all \"Bob Smith\" say \"hi\" now"))
        assertEquals(listOf("good bye"), run(Quotes(), "later"))
        assertEquals("§7Usage: /say all <to> <text...>", messages(Quotes(), "all x").last())

        calls.clear()
        CommandProcessor(Quotes()).process(RecordingSender(), arrayOf("pair", "two words", "x"))
        assertEquals(listOf<Any?>("two words", "x"), calls)
    }

    @Test
    fun `suggestions replace only the last word, also inside quotes`() {
        assertEquals(listOf("\"Bob Smith\"", "\"Bob Stone\""), suggest(Quotes(), "pair bo"))
        assertEquals(listOf("\"Bob Smith\"", "\"Bob Stone\""), suggest(Quotes(), "pair \"B"))
        assertEquals(listOf("Smith\"", "Stone\""), suggest(Quotes(), "pair \"Bob S"))
        assertEquals(listOf("Smith\"", "Stone\""), suggest(Quotes(), "pair \"Bob "))
        assertEquals(listOf("\"Ann\""), suggest(Quotes(), "pair \"a"))
        assertTrue(suggest(Quotes(), "pair \"Bob Smith\"").isEmpty())
        assertEquals(listOf("hello there"), suggest(Quotes(), "all \"Bob Smith\" h"))
        assertEquals(listOf("there"), suggest(Quotes(), "all Bob hello t"))
        assertEquals(listOf("all"), suggest(Quotes(), "a"))
    }

    @SubCommand("npc", aliases = ["n"], permission = "group.npc")
    class NpcGroup {
        @SubCommand("")
        fun main(sender: CommandSender) { calls += "main" }

        @SubCommand("skin set", aliases = ["use"], permission = "group.skin")
        fun skin(sender: CommandSender, @Arg("url") url: String) { calls += url }
    }

    @Command(name = "admin")
    class Admin {
        @SubCommand("")
        fun main(sender: CommandSender) { calls += "admin" }
        fun helper(sender: CommandSender, text: String) { calls += "helper" }
    }

    @Test
    fun `groups share their name, aliases and permission`() {
        val all = RecordingSender("group.npc", "group.skin")
        assertEquals(listOf("main"), run(Admin(), "npc", all, NpcGroup()))
        assertEquals(listOf("x"), run(Admin(), "n skin use x", all, NpcGroup()))
        assertTrue(run(Admin(), "npc skin set x", RecordingSender("group.skin"), NpcGroup()).isEmpty())
        assertTrue(run(Admin(), "npc skin set x", RecordingSender("group.npc"), NpcGroup()).isEmpty())
        assertEquals(listOf("skin"), suggest(Admin(), "npc ", all, NpcGroup()))
        assertTrue(suggest(Admin(), "", RecordingSender("group.skin"), NpcGroup()).isEmpty())
        assertThrows(IllegalArgumentException::class.java) { CommandProcessor(Admin(), listOf(Quotes())) }
    }

    @Test
    fun `an explicit main method closes other public methods`() {
        assertEquals(listOf("admin"), run(Admin(), ""))
        assertTrue(run(Admin(), "text").isEmpty())
    }

    @Command(name = "legacy")
    class Legacy {
        fun execute(sender: CommandSender, target: NullableTarget?) { calls += target?.name }

        @SubCommand("strict")
        fun strict(sender: CommandSender, target: StrictTarget) { calls += "strict" }

        @SubCommand("broken")
        fun broken(sender: CommandSender, target: BrokenTarget) { calls += "broken" }

        @SubCommand("handler")
        fun handler(sender: CommandSender, @TabComplete(Words::class) text: String) { calls += text }
    }

    class Words : TabHandler {
        override fun getSuggestions(sender: CommandSender, args: Array<String>) = TabUtils.filter(listOf("Red Hat", "Rye"), args)
    }

    @Test
    fun `injectors that return null or throw are reported`() {
        InjectorRegistry.register { _, args, index -> args.getOrNull(index)?.let { NullableTarget(it) } }
        InjectorRegistry.register<StrictTarget> { _, _, _ -> null }
        InjectorRegistry.register<BrokenTarget> { _, _, _ -> throw NoSuchElementException("gone") }

        assertEquals(listOf<Any?>(null), run(Legacy(), ""))
        assertEquals(listOf<Any?>("x"), run(Legacy(), "x"))
        assertEquals(
            listOf("§cError: Missing or invalid argument 'stricttarget'.", "§7Usage: /legacy strict <stricttarget>"),
            messages(Legacy(), "strict nope")
        )
        assertEquals(listOf("§cAn unexpected error occurred."), messages(Legacy(), "broken x"))
    }

    @Test
    fun `a tab handler sees the quoted text being typed`() {
        assertEquals(listOf("Hat\""), suggest(Legacy(), "handler \"Red H"))
        assertEquals(listOf("Rye"), suggest(Legacy(), "handler ry"))
    }

    @Command(name = "go")
    class Go {
        @SubCommand("to")
        fun to(sender: CommandSender, @Arg("position", greedy = true) at: Coordinates) { calls += at.x + at.y }

        @SubCommand("over")
        fun one(sender: CommandSender, a: Int) { calls += "one" }

        @SubCommand("over")
        fun two(sender: CommandSender, a: Int, b: Int) { calls += "two" }

        @SubCommand("fail")
        fun fail(sender: CommandSender) { throw CommandParseException("§cno") }
    }

    @Test
    fun `a greedy custom injector receives separate words and overloads are picked by count`() {
        InjectorRegistry.register { _, args, index -> Coordinates(args[index].toInt(), args[index + 1].toInt()) }
        assertEquals(listOf<Any?>(7), run(Go(), "to 3 4"))
        assertEquals(listOf<Any?>("one"), run(Go(), "over 1"))
        assertEquals(listOf<Any?>("two"), run(Go(), "over 1 2"))
        assertEquals(3, messages(Go(), "over 1 2 3").size)
        assertEquals(listOf("§cno"), messages(Go(), "fail"))
    }

    @Command(name = "me")
    class Me {
        @SubCommand("")
        fun main(player: LuxPlayer, @Arg("player", default = "@s") target: LuxPlayer) { calls += target.name }

        @SubCommand("offline")
        fun offline(sender: CommandSender, target: com.novaco.luxapi.commons.player.OfflinePlayer) { calls += target.name }
    }

    @Test
    fun `self selector and player-only methods`() = LuxTestServer().use {
        val players = ServiceManager.get(PlayerManager::class.java)!!
        val ann = FakeLuxPlayer("Ann")
        InjectorRegistry.register(PlayerInjector(players))
        InjectorRegistry.register(OfflinePlayerInjector(players, InMemoryPlayerLookupService()))

        assertEquals(listOf<Any?>("Ann"), run(Me(), "", ann))
        assertEquals(listOf<Any?>("Ann"), run(Me(), "offline @s", ann))
        assertEquals(listOf("§cThis command can only be executed by a player."), messages(Me(), ""))
        assertEquals("§cError: Only a player can use @s.", messages(Me(), "offline @s").first())
    }

    @Command(name = "async")
    class Background {
        @Async
        @SubCommand("ok")
        fun ok(sender: CommandSender, amount: Int) { calls += amount }

        @Async
        @SubCommand("fail")
        fun fail(sender: CommandSender) { error("boom") }
    }

    @Test
    fun `async methods read arguments first and report errors on the main thread`() {
        val previous = LuxAPI.schedulerProvider
        val steps = mutableListOf<String>()
        val scheduler = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(LuxScheduler::class.java)) { _, method, args ->
            steps += method.name
            (args.last() as Runnable).run()
            null
        } as LuxScheduler
        LuxAPI.schedulerProvider = { scheduler }
        try {
            assertEquals(listOf<Any?>(3), run(Background(), "ok 3"))
            assertEquals(listOf("runAsync"), steps)
            steps.clear()
            assertEquals("§cError: 'x' is not a valid number!", messages(Background(), "ok x").first())
            assertTrue(steps.isEmpty())
            assertEquals(listOf("§cAn internal error occurred while executing this command."), messages(Background(), "fail"))
            assertEquals(listOf("runAsync", "run"), steps)
        } finally {
            LuxAPI.schedulerProvider = previous
        }
    }

    @Command(name = "bad1")
    class OptionalPrimitive { fun main(sender: CommandSender, @Arg("n", optional = true) n: Int) {} }

    @Command(name = "bad2")
    class GreedyFirst { fun main(sender: CommandSender, @Arg("a", greedy = true) a: String, @Arg("b") b: String) {} }

    @Command(name = "bad3")
    class RequiredLast { fun main(sender: CommandSender, @Arg("a", optional = true) a: String?, b: String) {} }

    @Command(name = "bad4")
    class Empty

    @Test
    fun `impossible commands are rejected at registration`() {
        for (command in listOf(OptionalPrimitive(), GreedyFirst(), RequiredLast(), Empty())) {
            assertThrows(IllegalArgumentException::class.java) { CommandProcessor(command) }
        }
    }

    @Test
    fun `texts come from language files and typed text is not treated as a placeholder`(@TempDir folder: File) {
        File(folder, "en_us.json").writeText("""{"luxapi.command.unknown_subcommand": "nope: {input}"}""")
        LanguageManager.loadLanguages(folder)
        try {
            assertEquals("nope: %player_name%", messages(OnlySubCommands(), "%player_name%").first())
        } finally {
            folder.listFiles()!!.forEach { it.delete() }
            LanguageManager.loadLanguages(folder)
        }
    }

    @Test
    fun `a manager registers a command with groups`() {
        val manager = AbstractCommandManagerTest.TestCommandManager()
        manager.register(Admin(), NpcGroup())
        assertNotNull(manager.getCommand("admin")?.subCommands?.get("npc skin set"))
        assertNull(manager.getCommand("npc"))
    }
}
