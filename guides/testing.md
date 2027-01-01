# Testing your mod

[All guides](../README.md#guides)

`testing` gives your unit tests a fake server, so they need no Minecraft and run in milliseconds. It never goes into your mod's jar. The examples use JUnit 5.

```groovy
dependencies {
    testImplementation "io.github.nova-co:testing:1.11.0"
}
```

`1.11.0` is not released yet, see [Installation](../README.md#installation).

Say your mod has a daily reward:

```kotlin
class DailyReward {
    private val claimed = mutableSetOf<UUID>()

    fun claim(player: LuxPlayer) {
        if (!claimed.add(player.uniqueId)) return player.sendMessage("Come back tomorrow!")
        player.sendMessage("Here is your reward!")
        LuxAPI.getScheduler().runLater(100) { claimed -= player.uniqueId }
    }
}
```

The test lets a player join, and moves time forward by hand:

```kotlin
@Test
fun `a reward can be claimed again after 100 ticks`(): Unit = LuxTestServer().use { server ->
    val ash = server.join("Ash")
    val daily = DailyReward()

    daily.claim(ash)
    daily.claim(ash)
    server.scheduler.tick(100)
    daily.claim(ash)

    assertEquals(listOf("Here is your reward!", "Come back tomorrow!", "Here is your reward!"), ash.messages)
}
```

- A player has no permissions until you give them some: `server.join("Ash", permissions = setOf("mymod.shop"))`.
- Keep `: Unit` when you write a test with `=`. JUnit skips a test that returns something, without a warning.
- Besides `messages`, a player records `titles`, `actionBars`, `sounds`, `commands` and `kickReason`. Texts keep their `&` codes.
- `LuxAPI`, `PlayerManager`, `ServiceManager` and `EventBus` work as they do on a real server.

<details>
<summary><b>GUIs and money</b></summary>

```kotlin
fun openShop(player: LuxPlayer) = gui("Shop", rows = 1) {
    setItem(4, item("diamond", "Buy for 100") {
        val paid = LuxAPI.getEconomyService().withdraw(player, 100.0)
        player.sendMessage(if (paid) "Enjoy!" else "Not enough money")
    })
}.open(player)
```

```kotlin
@Test
fun `the shop takes money until it runs out`(): Unit = LuxTestServer().use { server ->
    val ash = server.join("Ash")
    server.economy.deposit(ash.uniqueId, 150.0)

    openShop(ash)
    val screen = ash.screen!!
    screen.click(4)
    screen.click(4)

    assertEquals("Shop", screen.title)
    assertEquals(50.0, server.economy.getBalance(ash))
    assertEquals(listOf("Enjoy!", "Not enough money"), ash.messages)
}
```

`ash.screen` is `null` when no GUI is open.

</details>

<details>
<summary><b>Events</b></summary>

`server.record` collects every event of one class from then on.

```kotlin
class LevelUpEvent(val player: LuxPlayer, val level: Int) : LuxEvent

class Levels {
    private val levels = mutableMapOf<UUID, Int>()

    fun levelUp(player: LuxPlayer) {
        val level = levels.merge(player.uniqueId, 1, Int::plus)!!
        EventBus.fire(LevelUpEvent(player, level))
    }
}
```

```kotlin
@Test
fun `a level up fires an event`(): Unit = LuxTestServer().use { server ->
    val levelUps = server.record<LevelUpEvent>()
    val levels = Levels()
    val ash = server.join("Ash")

    levels.levelUp(ash)
    levels.levelUp(ash)

    assertEquals(listOf(1, 2), levelUps.map { it.level })
}
```

</details>

<details>
<summary><b>Saved data with <code>Attributes</code></b></summary>

Call `LuxDatabase.init()` after you open the server. The data is kept in memory, in `server.dataStore`.

```kotlin
data class Wallet(var coins: Long = 0)

object MyMod {
    val wallets = Attributes.player("mymod:wallet") { Wallet() }
}
```

```kotlin
@Test
fun `coins are still there after rejoining`(): Unit = LuxTestServer().use { server ->
    LuxDatabase.init()
    val ash = server.join("Ash")
    server.scheduler.tickUntil { MyMod.wallets[ash] != null }
    MyMod.wallets[ash]!!.coins = 50
    server.quit(ash)

    val again = server.join("Ash")
    server.scheduler.tickUntil { MyMod.wallets[again] != null }

    assertEquals(50, MyMod.wallets[again]!!.coins)
}
```

A value is `null` right after a player joins, as on a real server, so wait for it with `tickUntil`.

</details>

<details>
<summary><b>Your own SQL</b></summary>

Use a real SQLite file in a temporary folder. This needs no `LuxTestServer`.

```kotlin
fun startDatabase(folder: File) {
    MigrationRunner.register("mymod", Migration(1, "create ranking") { connection ->
        connection.createStatement().use { it.execute("CREATE TABLE ranking (name TEXT PRIMARY KEY, wins INTEGER)") }
    })
    LuxDatabase.init(DatabaseConfig(), folder)
}

class Ranking(private val database: DatabaseService) {
    fun add(name: String, wins: Int) = database.update("INSERT INTO ranking VALUES (?, ?)").bind(name, wins).execute()

    fun best(): String? = database.query("SELECT name FROM ranking ORDER BY wins DESC")
        .map { it.getString("name") }.executeOne()
}
```

```kotlin
@TempDir
lateinit var folder: File

@AfterEach
fun closeDatabase() = LuxDatabase.shutdown()

@Test
fun `the player with the most wins is best`() {
    startDatabase(folder)
    val ranking = Ranking(LuxAPI.getService<DatabaseService>()!!)

    ranking.add("Ash", 3)
    ranking.add("Misty", 5)

    assertEquals("Misty", ranking.best())
}
```

</details>

<details>
<summary><b>Good to know</b></summary>

- Opening and closing `LuxTestServer` removes every service and listener. Register your own after you open it, in every test.
- Only one `LuxTestServer` can be open at a time, so do not run these tests in parallel in one process.
- An assertion inside an event listener does not fail the test, because `EventBus` only logs it. Record the event and check it afterwards.
- Asynchronous tasks run on the test's own thread. A task that waits for another task, for example with `join()`, therefore never ends. Use `thenAccept` in the task, or `server.scheduler.await(future)` in the test.
- `EconomyService` and `DataStore` always exist in `LuxTestServer`. On a real server they only exist if something registers them, as `LuxDatabase.init` does for `DataStore`.
- Cooldowns of GUI items and menus use the real clock. Ticks do not shorten them.
- Register an attribute once, for example in an `object`. A second registration of the same id throws.
- With `LuxTestServer`, `Attributes` stay in memory even after `LuxDatabase.init(config, folder)`. To store them in SQLite, first call `ServiceManager.unregister(DataStore::class.java)`.
- A test that opened SQLite must call `LuxDatabase.shutdown()` at the end. Windows cannot delete the temporary folder while the file is open.

</details>
