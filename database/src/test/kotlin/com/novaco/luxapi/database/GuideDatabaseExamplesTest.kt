package com.novaco.luxapi.database

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.database.attribute.Attributes
import com.novaco.luxapi.database.config.DatabaseConfig
import com.novaco.luxapi.database.migration.Migration
import com.novaco.luxapi.database.migration.MigrationRunner
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.testing.LuxTestServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

data class Wallet(var coins: Long = 0)

object MyMod {
    val wallets = Attributes.player("mymod:wallet") { Wallet() }
}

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

/**
 * Runs the examples of the testing guide that need a database. The guide has the same code.
 */
class GuideDatabaseExamplesTest {

    /**
     * Keeps the attribute and the table of the guide out of the other tests.
     */
    @AfterEach
    fun forgetExamples() {
        Attributes.clear()
        MigrationRunner.reset()
    }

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
}
