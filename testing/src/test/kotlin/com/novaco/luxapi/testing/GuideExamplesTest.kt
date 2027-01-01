package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.LuxEvent
import com.novaco.luxapi.commons.gui.gui
import com.novaco.luxapi.commons.gui.item
import com.novaco.luxapi.commons.player.LuxPlayer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

class DailyReward {
    private val claimed = mutableSetOf<UUID>()

    fun claim(player: LuxPlayer) {
        if (!claimed.add(player.uniqueId)) return player.sendMessage("Come back tomorrow!")
        player.sendMessage("Here is your reward!")
        LuxAPI.getScheduler().runLater(100) { claimed -= player.uniqueId }
    }
}

class LevelUpEvent(val player: LuxPlayer, val level: Int) : LuxEvent

class Levels {
    private val levels = mutableMapOf<UUID, Int>()

    fun levelUp(player: LuxPlayer) {
        val level = levels.merge(player.uniqueId, 1, Int::plus)!!
        EventBus.fire(LevelUpEvent(player, level))
    }
}

fun openShop(player: LuxPlayer) = gui("Shop", rows = 1) {
    setItem(4, item("diamond", "Buy for 100") {
        val paid = LuxAPI.getEconomyService().withdraw(player, 100.0)
        player.sendMessage(if (paid) "Enjoy!" else "Not enough money")
    })
}.open(player)

/**
 * Runs the examples of the testing guide, which has the same code.
 */
class GuideExamplesTest {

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

    @Test
    fun `a level up fires an event`(): Unit = LuxTestServer().use { server ->
        val levelUps = server.record<LevelUpEvent>()
        val levels = Levels()
        val ash = server.join("Ash")

        levels.levelUp(ash)
        levels.levelUp(ash)

        assertEquals(listOf(1, 2), levelUps.map { it.level })
    }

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
}
