package com.novaco.luxapi.database.attribute

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.data.DataStore
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.database.DatabaseTasks
import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.ManualScheduler
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException

/**
 * Runs JSON attributes against a real SQLite file. Subclasses run the same tests on other storage.
 */
open class AttributesTest {

    data class Wallet(var coins: Long = 0, var note: String? = "new", val tags: MutableList<String> = mutableListOf())

    class NoDefaults(var coins: Long, var rank: String)

    @TempDir
    lateinit var folder: File

    private lateinit var scheduler: ManualScheduler
    protected val player = FakeLuxPlayer()
    private val previousScheduler = LuxAPI.schedulerProvider

    @BeforeEach
    fun setUp() {
        scheduler = ManualScheduler()
        LuxAPI.schedulerProvider = { scheduler }
        start()
    }

    @AfterEach
    fun tearDown() {
        LuxDatabase.shutdown()
        Attributes.clear()
        ServiceManager.clear()
        EventBus.clear()
        LuxAPI.schedulerProvider = previousScheduler
    }

    /**
     * Connects to the storage under test.
     */
    protected open fun start() = LuxDatabase.init(DatabaseConfig(), folder)

    /**
     * Makes every load and save fail until [repairStorage].
     */
    protected open fun breakStorage() = sql("ALTER TABLE luxapi_data RENAME TO hidden")

    /**
     * Undoes [breakStorage].
     */
    protected open fun repairStorage() = sql("ALTER TABLE hidden RENAME TO luxapi_data")

    private fun sql(statement: String) {
        ServiceManager.get(DatabaseService::class.java)!!.getConnection().use { it.createStatement().execute(statement) }
    }

    private fun restart() {
        LuxDatabase.shutdown()
        Attributes.clear()
        start()
    }

    private fun join(who: FakeLuxPlayer = player) = EventBus.fire(PlayerJoinEvent(who))
    private fun quit(who: FakeLuxPlayer = player) = EventBus.fire(PlayerQuitEvent(who))

    private fun repeating() = scheduler.tasks.filter { it.period > 0 }

    private fun wallets() = Attributes.player("test:wallet") { Wallet() }

    private fun <T : Any> Attribute<UUID, T>.loaded(who: FakeLuxPlayer = player): T {
        scheduler.tickUntil { this[who] != null }
        return this[who]!!
    }

    /**
     * Counts the values stored by the current test.
     */
    protected open fun rows(): Int = ServiceManager.get(DatabaseService::class.java)!!.getConnection().use { connection ->
        connection.createStatement().executeQuery("SELECT COUNT(*) FROM luxapi_data").use { it.next(); it.getInt(1) }
    }

    @Test
    fun `value is null until loaded and survives a restart`() {
        val wallets = wallets()
        join()
        assertNull(wallets[player])

        wallets.loaded().coins = 50
        wallets.loaded().note = null
        wallets.loaded().tags += "vip"
        quit()
        assertNull(wallets[player])

        restart()
        val again = wallets()
        join()
        assertEquals(Wallet(50, null, mutableListOf("vip")), again.loaded())
    }

    @Test
    fun `quick rejoin sees the value saved on quit`() {
        val wallets = wallets()
        join()
        wallets.loaded()
        repeat(25) { round ->
            wallets.loaded().coins = round + 1L
            quit()
            join()
            assertEquals(round + 1L, wallets.loaded().coins)
        }
    }

    @Test
    fun `quitting before the load finishes keeps stored data`() {
        val wallets = wallets()
        scheduler.await(wallets.edit(player.uniqueId) { coins = 500 })
        join()
        quit()
        join()
        assertEquals(500, wallets.loaded().coins)
    }

    @Test
    fun `server stop saves without any tick`() {
        val wallets = wallets()
        join()
        wallets.loaded().coins = 7
        EventBus.fire(ServerStopEvent())
        assertNull(wallets[player])
        assertEquals(7, scheduler.await(wallets.read(player.uniqueId)).coins)
    }

    @Test
    fun `server stop waits for a store that saves slowly`() {
        val wallets = wallets()
        var isSaved = false
        ServiceManager.register(DataStore::class.java, object : DataStore {
            override fun load(namespace: String, key: String) = CompletableFuture.completedFuture<String?>(null)
            override fun save(namespace: String, key: String, data: String): CompletableFuture<Void> =
                CompletableFuture.runAsync {
                    Thread.sleep(300)
                    isSaved = true
                }
        })
        join()
        wallets.loaded().coins = 7
        EventBus.fire(ServerStopEvent())
        assertTrue(isSaved)
    }

    @Test
    fun `failed save is tried again at the next auto save`() {
        val wallets = wallets()
        join()
        wallets.loaded().coins = 5
        breakStorage()
        Attributes.saveAll()
        assertTrue(DatabaseTasks.finish(10_000))
        repairStorage()
        assertEquals(0, rows())
        Attributes.saveAll()
        assertTrue(DatabaseTasks.finish(10_000))
        assertEquals(1, rows())
    }

    @Test
    fun `keys that differ only in letter case stay separate`() {
        val guilds = Attributes.shared("test:guild", { null as String? }) { Wallet() }
        scheduler.await(guilds.edit("red") { note = "ก😀" })
        scheduler.await(guilds.edit("RED") { coins = 2 })
        assertEquals(Wallet(0, "ก😀"), scheduler.await(guilds.read("red")))
        assertEquals(2, scheduler.await(guilds.read("RED")).coins)
    }

    @Test
    fun `server stop finishes an offline edit that never got a tick`() {
        val wallets = wallets()
        val edit = wallets.edit(player.uniqueId) { coins += 5 }
        EventBus.fire(ServerStopEvent())
        assertTrue(edit.isDone)
        restart()
        assertEquals(5, scheduler.await(wallets().read(player.uniqueId)).coins)
    }

    @Test
    fun `broken stored text stays untouched`() {
        val store = ServiceManager.get(DataStore::class.java)!!
        store.save("test:wallet", player.uniqueId.toString(), "{not json").join()
        val wallets = wallets()
        var loads = 0
        wallets.onLoad { _, _ -> loads++ }

        join()
        val edit = wallets.edit(player.uniqueId) { coins = 1 }
        scheduler.tickUntil { edit.isDone }
        quit()

        assertTrue(edit.isCompletedExceptionally)
        assertNull(wallets[player])
        assertEquals(0, loads)
        assertEquals("{not json", store.load("test:wallet", player.uniqueId.toString()).join())
    }

    @Test
    fun `failed database read is not treated as a new player`() {
        val wallets = wallets()
        scheduler.await(wallets.edit(player.uniqueId) { coins = 500 })
        breakStorage()

        join()
        val read = wallets.read(player.uniqueId)
        scheduler.tickUntil { read.isDone }
        assertTrue(read.isCompletedExceptionally)
        assertNull(wallets[player])

        repairStorage()
        wallets.refresh(player)
        assertEquals(500, wallets.loaded().coins)
    }

    @Test
    fun `offline edits add up and reads do not create rows`() {
        val wallets = wallets()
        val id = player.uniqueId
        assertEquals(0, scheduler.await(wallets.read(id)).coins)
        assertEquals(0, rows())

        val edits = List(20) { wallets.edit(id) { coins += 1 } }
        edits.forEach { scheduler.await(it) }
        assertEquals(20, scheduler.await(wallets.read(id)).coins)
        assertNull(wallets[id])
        assertEquals(1, rows())
    }

    @Test
    fun `edit changes the live value of an online player`() {
        val wallets = wallets()
        join()
        val live = wallets.loaded()
        assertSame(live, scheduler.await(wallets.edit(player.uniqueId) { coins = 9 }))
        assertEquals(9, wallets[player]!!.coins)
        assertSame(live, scheduler.await(wallets.read(player.uniqueId)))
    }

    @Test
    fun `edit that throws changes nothing`() {
        val wallets = wallets()
        scheduler.await(wallets.edit(player.uniqueId) { coins = 100 })
        join()
        wallets.loaded()
        val edit = wallets.edit(player.uniqueId) {
            coins -= 80
            error("not allowed")
        }
        val failure = assertThrows(CompletionException::class.java) { scheduler.await(edit) }
        assertEquals("not allowed", failure.cause?.message)
        assertEquals(100, wallets.loaded().coins)
        quit()
        assertEquals(100, scheduler.await(wallets.read(player.uniqueId)).coins)
    }

    @Test
    fun `first join stores the default once`() {
        val stamps = Attributes.player("test:stamp") { mutableMapOf("id" to UUID.randomUUID().toString()) }
        join()
        val first = stamps.loaded().toMap()
        quit()
        join()
        assertEquals(first, stamps.loaded())
        stamps.loaded().clear()
        quit()
        join()
        assertEquals(emptyMap<String, String>(), stamps.loaded())
    }

    @Test
    fun `fields added later get their default`() {
        val store = ServiceManager.get(DataStore::class.java)!!
        store.save("test:old", player.uniqueId.toString(), """{"coins":3}""").join()
        val attribute = Attributes.player("test:old") { NoDefaults(0, "member") }
        val value = scheduler.await(attribute.read(player.uniqueId))
        assertEquals(3, value.coins)
        assertEquals("member", value.rank)
    }

    @Test
    fun `values with generic types keep their element types`() {
        val homes = Attributes.player("test:homes") { mutableMapOf<String, Wallet>() }
        scheduler.await(homes.edit(player.uniqueId) { put("base", Wallet(4)) })
        val home: Wallet = scheduler.await(homes.read(player.uniqueId)).getValue("base")
        assertEquals(4, home.coins)
    }

    @Test
    fun `auto save writes only changed values`() {
        val wallets = wallets()
        join()
        wallets.loaded()
        val task = repeating().single()
        assertEquals(6000, task.period)

        scheduler.tick(6000)
        scheduler.tickUntil { rows() == 1 }
        wallets.loaded().coins = 12
        scheduler.tick(6000)

        val stored = ServiceManager.get(DataStore::class.java)!!.load("test:wallet", player.uniqueId.toString()).join()
        assertTrue(stored!!.contains("\"coins\":12"))

        Attributes.autoSaveTicks = 100
        try {
            assertTrue(task.isCancelled)
            assertEquals(100, repeating().last().period)
        } finally {
            Attributes.autoSaveTicks = 6000
        }
    }

    @Test
    fun `onLoad runs on the main thread with the loaded value`() {
        val seen = mutableListOf<Pair<Thread, Long>>()
        val wallets = wallets().onLoad { _, wallet -> seen += Thread.currentThread() to wallet.coins }
            .onLoad { _, _ -> error("broken listener") }
            .onLoad { _, wallet -> wallet.coins++ }
        scheduler.await(wallets.edit(player.uniqueId) { coins = 3 })
        join()
        scheduler.tickUntil { wallets[player]?.coins == 4L }
        assertEquals(listOf(Thread.currentThread() to 3L), seen)
    }

    @Test
    fun `registering late loads players who are already online`() {
        join()
        val wallets = wallets()
        assertEquals(0, wallets.loaded().coins)
    }

    @Test
    fun `an id can only be registered once`() {
        wallets()
        assertThrows(IllegalArgumentException::class.java) { wallets() }
        assertThrows(IllegalArgumentException::class.java) { Attributes.player("  ") { Wallet() } }
    }

    @Test
    fun `shared value is one object for all members`() {
        val other = FakeLuxPlayer()
        val loner = FakeLuxPlayer()
        val guildOf = mutableMapOf<UUID, String?>(player.uniqueId to "red", other.uniqueId to "red")
        val greeted = mutableListOf<UUID>()
        val guilds = Attributes.shared("test:guild", { guildOf[it.uniqueId] }) { Wallet() }
            .onLoad { member, _ -> greeted += member.uniqueId }

        join()
        join(other)
        join(loner)
        scheduler.tickUntil { greeted.size == 2 }
        assertSame(guilds[player], guilds[other])
        assertNull(guilds[loner])

        guilds[player]!!.coins = 30
        quit()
        assertEquals(30, guilds["red"]!!.coins)
        quit(other)
        assertNull(guilds["red"])
        assertEquals(30, scheduler.await(guilds.read("red")).coins)
    }

    @Test
    fun `refresh follows a player to another shared value`() {
        var guild: String? = null
        val guilds = Attributes.shared("test:guild", { guild }) { Wallet() }
        join()
        scheduler.tick()
        assertNull(guilds[player])

        guild = "red"
        guilds.refresh(player)
        scheduler.tickUntil { guilds[player] != null }
        guilds[player]!!.coins = 1

        guild = "blue"
        guilds.refresh(player)
        scheduler.tickUntil { guilds["blue"] != null }
        assertEquals(0, guilds[player]!!.coins)
        assertNull(guilds["red"])
        assertEquals(1, scheduler.await(guilds.read("red")).coins)

        quit()
        guilds.refresh(player)
        scheduler.tick()
        assertNull(guilds["blue"])
    }

    private fun store() = ServiceManager.get(DataStore::class.java)!!

    private fun stored(id: String = "test:wallet", key: String = player.uniqueId.toString()): String? =
        store().load(id, key).join()

    private fun put(json: String, id: String = "test:wallet", key: String = player.uniqueId.toString()) {
        store().save(id, key, json).join()
    }

    private fun walletsWith(vararg migrations: AttributeMigration) =
        Attributes.player("test:wallet", migrations.toList()) { Wallet() }

    private fun renameMoney(onRun: () -> Unit = {}) = AttributeMigration(1, "rename money") { json ->
        onRun()
        json.add("coins", json.remove("money"))
    }

    private fun failure(future: CompletableFuture<*>): String {
        scheduler.tickUntil { future.isDone }
        return assertThrows(CompletionException::class.java) { future.join() }.cause!!.message!!
    }

    @Test
    fun `an old value is upgraded and saved with its version`() {
        put("""{"money":5}""")
        val wallets = walletsWith(renameMoney())
        join()
        assertEquals(5, wallets.loaded().coins)
        quit()

        val json = stored()!!
        assertTrue(json.contains("\"coins\":5") && json.contains("\"luxapi:version\":1"), json)
        assertFalse(json.contains("money"), json)
    }

    @Test
    fun `steps run in version order from the stored version`() {
        put("""{"coins":5,"luxapi:version":1}""")
        val applied = mutableListOf<Int>()
        var keys = emptySet<String>()
        val wallets = walletsWith(
            AttributeMigration(3, "third") { applied += 3 },
            AttributeMigration(1, "first") { applied += 1 },
            AttributeMigration(2, "second") {
                applied += 2
                keys = it.keySet().toSet()
            }
        )
        assertEquals(5, scheduler.await(wallets.read(player.uniqueId)).coins)
        assertEquals(listOf(2, 3), applied)
        assertEquals(setOf("coins"), keys)
    }

    @Test
    fun `a new value starts at the current version`() {
        var runs = 0
        val wallets = walletsWith(AttributeMigration(1, "first") { runs++ }, AttributeMigration(2, "second") { runs++ })
        join()
        wallets.loaded()
        quit()
        assertTrue(stored()!!.contains("\"luxapi:version\":2"), stored())

        join()
        wallets.loaded()
        assertEquals(0, runs)
    }

    @Test
    fun `an upgrade is saved once for an offline player`() {
        put("""{"money":5}""")
        var runs = 0
        val wallets = walletsWith(renameMoney { runs++ })
        repeat(2) { assertEquals(5, scheduler.await(wallets.read(player.uniqueId)).coins) }
        assertEquals(1, runs)
        assertTrue(stored()!!.contains("\"luxapi:version\":1"), stored())
    }

    @Test
    fun `a value that cannot be upgraded stays untouched`() {
        val broken = AttributeMigration(1, "broken step") { error("simulated failure") }
        val fine = AttributeMigration(1, "fine") {}
        val cases = listOf(
            Triple(broken, """{"money":5}""", "broken step"),
            Triple(fine, """{"coins":5,"luxapi:version":9}""", "9"),
            Triple(fine, """{"coins":5,"luxapi:version":"1"}""", "whole number"),
            Triple(fine, """{"coins":5,"luxapi:version":1.5}""", "whole number"),
            Triple(fine, """{"coins":5,"luxapi:version":-1}""", "whole number"),
            Triple(fine, "[1]", "JSON object")
        )
        cases.forEachIndexed { index, (_, json, _) -> put(json, "test:bad-$index") }
        val attributes = cases.mapIndexed { index, (step, _, _) ->
            Attributes.player("test:bad-$index", listOf(step)) { Wallet() }
        }
        join()
        cases.zip(attributes).forEach { (case, attribute) ->
            val message = failure(attribute.read(player.uniqueId))
            assertTrue(message.contains(case.third), message)
            assertNull(attribute[player])
        }
        quit()
        cases.forEachIndexed { index, (_, json, _) -> assertEquals(json, stored("test:bad-$index")) }
    }

    @Test
    fun `a version without steps in the code is refused`() {
        val json = """{"coins":5,"luxapi:version":1}"""
        put(json)
        val wallets = wallets()
        join()
        assertTrue(failure(wallets.read(player.uniqueId)).contains("version 1"))
        quit()
        assertEquals(json, stored())
    }

    @Test
    fun `a text that contains the version key is not a version`() {
        val wallets = wallets()
        scheduler.await(wallets.edit(player.uniqueId) {
            note = "luxapi:version"
            tags += "\"luxapi:version\""
        })
        val expected = Wallet(0, "luxapi:version", mutableListOf("\"luxapi:version\""))
        assertEquals(expected, scheduler.await(wallets.read(player.uniqueId)))
    }

    @Test
    fun `a map never contains the version`() {
        fun levels() = Attributes.player("test:levels", listOf(AttributeMigration(1, "nothing") {})) { mutableMapOf<String, Int>() }
        put("""{"a":1}""", "test:levels")
        val levels = levels()
        join()
        assertEquals(mapOf("a" to 1), levels.loaded())
        quit()
        assertTrue(stored("test:levels")!!.contains("luxapi:version"))

        restart()
        val again = levels()
        join()
        assertEquals(mapOf("a" to 1), again.loaded())
    }

    @Test
    fun `edit that throws keeps an upgraded value`() {
        put("""{"money":5}""")
        val wallets = walletsWith(renameMoney())
        join()
        wallets.loaded()
        failure(wallets.edit(player.uniqueId) {
            coins = 0
            error("not allowed")
        })
        assertEquals(5, wallets.loaded().coins)
    }

    @Test
    fun `steps need a type stored as an object`() {
        val steps = listOf(AttributeMigration(1, "nothing") {})
        assertThrows(IllegalArgumentException::class.java) { Attributes.player("test:list", steps) { mutableListOf<String>() } }
        assertThrows(IllegalArgumentException::class.java) { Attributes.player("test:number", steps) { 0L } }
        Attributes.player("test:list") { mutableListOf<String>() }
        Attributes.player("test:number") { 0L }
    }

    @Test
    fun `versions must be 1 or higher and unique`() {
        assertThrows(IllegalArgumentException::class.java) { AttributeMigration(0, "zero") {} }
        assertThrows(IllegalArgumentException::class.java) {
            walletsWith(AttributeMigration(1, "a") {}, AttributeMigration(1, "b") {})
        }
    }

    @Test
    fun `shared values are upgraded too`() {
        put("""{"money":5}""", "test:guild", "red")
        val guilds = Attributes.shared("test:guild", { null as String? }, listOf(renameMoney())) { Wallet() }
        assertEquals(5, scheduler.await(guilds.read("red")).coins)
    }

    @Test
    fun `nulls and special numbers survive with steps`() {
        val rates = Attributes.player("test:rates", listOf(AttributeMigration(1, "nothing") {})) { mutableMapOf<String, Double?>() }
        val expected = mapOf("none" to null, "nan" to Double.NaN, "big" to Double.POSITIVE_INFINITY)
        scheduler.await(rates.edit(player.uniqueId) { putAll(expected) })
        assertEquals(expected, scheduler.await(rates.read(player.uniqueId)))
    }

    @Test
    fun `an attribute without steps stores the same JSON as before`() {
        scheduler.await(wallets().edit(player.uniqueId) { coins = 5 })
        assertEquals("""{"coins":5,"note":"new","tags":[]}""", stored())
    }

    @Test
    fun `initializing twice does not load twice`() {
        LuxDatabase.init()
        var loads = 0
        val wallets = wallets().onLoad { _, _ -> loads++ }
        join()
        wallets.loaded()
        scheduler.await(wallets.read(player.uniqueId))
        assertEquals(1, loads)
        assertNotNull(wallets[player])
        assertFalse(rows() > 1)
    }
}
