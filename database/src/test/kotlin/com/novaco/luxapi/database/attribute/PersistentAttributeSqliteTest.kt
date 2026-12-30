package com.novaco.luxapi.database.attribute

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.event.server.ServerStopEvent
import com.novaco.luxapi.commons.service.ServiceManager
import com.novaco.luxapi.database.LuxDatabase
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.testing.FakeLuxPlayer
import com.novaco.luxapi.testing.ManualScheduler
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.UUID

/**
 * An attribute with handwritten SQL that uses the query helpers, as consumers do.
 */
class SqlWallet(uuid: UUID) : PersistentAttribute(uuid) {
    var coins = 0L
    var loadedOn: Thread? = null

    override fun loadData(service: DatabaseService) {
        coins = service.query("SELECT coins FROM wallets WHERE uuid = ?").bind(uuid).map { it.getLong(1) }.executeOne() ?: 0
    }

    override fun saveData(service: DatabaseService) {
        service.update("REPLACE INTO wallets (uuid, coins) VALUES (?, ?)").bind(uuid, coins).execute()
    }

    override fun onLoaded() {
        loadedOn = Thread.currentThread()
    }
}

/**
 * Runs SQL-based attributes against a real SQLite file.
 */
class PersistentAttributeSqliteTest {

    @TempDir
    lateinit var folder: File

    private lateinit var scheduler: ManualScheduler
    private lateinit var service: DatabaseService
    private val player = FakeLuxPlayer()
    private val previousScheduler = LuxAPI.schedulerProvider

    @BeforeEach
    fun setUp() {
        scheduler = ManualScheduler()
        LuxAPI.schedulerProvider = { scheduler }
        LuxDatabase.init(DatabaseConfig(), folder)
        PersistentAttributes.registerAttribute(SqlWallet::class.java)
        service = ServiceManager.get(DatabaseService::class.java)!!
        sql("CREATE TABLE wallets (uuid TEXT PRIMARY KEY, coins INTEGER)")
        sql("INSERT INTO wallets VALUES ('${player.uniqueId}', 500)")
    }

    @AfterEach
    fun tearDown() {
        LuxDatabase.shutdown()
        PersistentAttributes.clear()
        ServiceManager.clear()
        EventBus.clear()
        LuxAPI.schedulerProvider = previousScheduler
    }

    private fun sql(statement: String) {
        service.getConnection().use { it.createStatement().execute(statement) }
    }

    private fun storedCoins(): Long =
        service.query("SELECT coins FROM wallets").map { it.getLong(1) }.execute().single()

    private fun join() = EventBus.fire(PlayerJoinEvent(player))
    private fun quit() = EventBus.fire(PlayerQuitEvent(player))

    private fun loaded(): SqlWallet {
        scheduler.tickUntil { player.getAttribute<SqlWallet>()?.loadedOn != null }
        return player.getAttribute<SqlWallet>()!!
    }

    @Test
    fun `loads and saves through the query helpers`() {
        join()
        assertEquals(500, loaded().coins)
        assertEquals(Thread.currentThread(), loaded().loadedOn)
        loaded().coins = 501
        quit()
        join()
        assertEquals(501, loaded().coins)
    }

    @Test
    fun `failed load leaves the attribute unloaded and the row untouched`() {
        sql("ALTER TABLE wallets RENAME TO hidden")
        join()
        assertTrue(com.novaco.luxapi.database.DatabaseTasks.finish(5000))
        assertFalse(player.getAttribute<SqlWallet>()!!.isLoaded)
        sql("ALTER TABLE hidden RENAME TO wallets")
        quit()
        assertTrue(com.novaco.luxapi.database.DatabaseTasks.finish(5000))
        assertEquals(500, storedCoins())
    }

    @Test
    fun `server stop saves without any tick`() {
        join()
        loaded().coins = 8
        EventBus.fire(ServerStopEvent())
        assertEquals(8, storedCoins())
    }

    @Test
    fun `quit stops the attribute's own auto save`() {
        join()
        loaded().enableAutoSave(20)
        val task = scheduler.tasks.single { it.period > 0 }
        quit()
        assertTrue(task.isCancelled)
    }
}
