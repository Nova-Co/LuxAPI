package com.novaco.luxapi.cobblemon.boss

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.battles.BattleStartedEvent
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonFaintedEvent
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.novaco.luxapi.cobblemon.boss.aggro.BossAggroManager
import com.novaco.luxapi.cobblemon.boss.aggro.BossDamageListener
import com.novaco.luxapi.cobblemon.boss.event.BossHooks
import com.novaco.luxapi.cobblemon.boss.phase.BossPhase
import com.novaco.luxapi.cobblemon.boss.phase.BossPhaseManager
import com.novaco.luxapi.cobblemon.boss.reward.BossRewardManager
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.players.PlayerList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException
import java.util.UUID

class BossDefeatListenerTest {

    companion object {
        private const val MAX_HEALTH = 100
        private val defeats = mutableListOf<List<Pair<UUID, Double>>>()
        private var listenerFails = false

        @JvmStatic
        @BeforeAll
        fun registerListeners() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
            BossDefeatListener.register()
            BossHooks.onBossDefeated { if (listenerFails) throw IOException("broken listener") }
            BossRewardManager.register()
            BossHooks.onBossDefeated { defeats.add(it.topDamagers) }
        }
    }

    private val rewarded = mutableListOf<UUID>()
    private val playerList = mock<PlayerList>()
    private val server = mock<MinecraftServer>()
    private val pokemon = mock<Pokemon>()
    private val boss = mock<PokemonEntity>()
    private val bossActor = mock<BattleActor>()

    @BeforeEach
    fun setUpBoss() {
        defeats.clear()
        listenerFails = false
        val bossId = "boss-${UUID.randomUUID()}"
        val bossUuid = UUID.randomUUID()
        whenever(server.playerList).thenReturn(playerList)
        whenever(boss.uuid).thenReturn(bossUuid)
        whenever(boss.server).thenReturn(server)
        whenever(boss.tags).thenReturn(mutableSetOf("lux_is_boss", "lux_boss_id:$bossId"))
        whenever(boss.pokemon).thenReturn(pokemon)
        whenever(pokemon.entity).thenReturn(boss)
        bossHealth(MAX_HEALTH)
        val battlePokemon = BattlePokemon(pokemon)
        whenever(bossActor.pokemonList).thenReturn(mutableListOf(battlePokemon))
        BossRewardManager.createPool(bossId) {
            participationReward { rewarded.add(it.uuid) }
        }
    }

    private fun bossHealth(value: Int) {
        whenever(pokemon.currentHealth).thenReturn(value)
    }

    private fun player(): PlayerBattleActor {
        val id = UUID.randomUUID()
        val player = mock<ServerPlayer>()
        whenever(player.uuid).thenReturn(id)
        whenever(playerList.getPlayer(id)).thenReturn(player)
        val actor = mock<PlayerBattleActor>()
        whenever(actor.entity).thenReturn(player)
        whenever(actor.pokemonList).thenReturn(mutableListOf())
        return actor
    }

    private fun startBattle(vararg players: PlayerBattleActor): PokemonBattle {
        val battleId = UUID.randomUUID()
        val battle = mock<PokemonBattle>()
        whenever(battle.battleId).thenReturn(battleId)
        whenever(battle.actors).thenReturn(players.toList() + bossActor)
        val event = mock<BattleStartedEvent.Post>()
        whenever(event.battle).thenReturn(battle)
        CobblemonEvents.BATTLE_STARTED_POST.post(event)
        return battle
    }

    private fun damageTo(health: Int) {
        bossHealth(health)
        BossDefeatListener.tick()
    }

    /** Cobblemon heals the wild Pokemon and ends the battle before it posts the victory. */
    private fun win(battle: PokemonBattle, vararg players: PlayerBattleActor) {
        bossHealth(MAX_HEALTH)
        whenever(battle.ended).thenReturn(true)
        val event = mock<BattleVictoryEvent>()
        whenever(event.battle).thenReturn(battle)
        whenever(event.winners).thenReturn(players.toList())
        CobblemonEvents.BATTLE_VICTORY.post(event)
    }

    private fun hitInOverworld(player: PlayerBattleActor, amount: Double) {
        BossDamageListener.recordDamage(boss, player.entity!!, amount)
    }

    private fun faint() {
        bossHealth(0)
        val event = mock<PokemonFaintedEvent>()
        whenever(event.pokemon).thenReturn(pokemon)
        CobblemonEvents.POKEMON_FAINTED.post(event)
    }

    private fun PlayerBattleActor.id(): UUID = entity!!.uuid

    @Test
    fun `battle damage is credited and pays the reward`() {
        val player = player()
        val battle = startBattle(player)

        damageTo(60)
        damageTo(0)
        win(battle, player)

        assertEquals(listOf(listOf(player.id() to 100.0)), defeats)
        assertEquals(listOf(player.id()), rewarded)
    }

    @Test
    fun `one hit knockout pays the reward`() {
        val player = player()
        val battle = startBattle(player)

        damageTo(0)
        win(battle, player)

        assertEquals(listOf(listOf(player.id() to 100.0)), defeats)
        assertEquals(listOf(player.id()), rewarded)
    }

    @Test
    fun `damage is split evenly between players`() {
        val first = player()
        val second = player()
        val battle = startBattle(first, second)

        damageTo(0)
        win(battle, first, second)

        assertEquals(mapOf(first.id() to 50.0, second.id() to 50.0), defeats.single().toMap())
        assertEquals(setOf(first.id(), second.id()), rewarded.toSet())
    }

    @Test
    fun `healing is not subtracted from the damage dealt`() {
        val player = player()
        val battle = startBattle(player)

        damageTo(50)
        damageTo(80)
        damageTo(0)
        win(battle, player)

        assertEquals(listOf(listOf(player.id() to 130.0)), defeats)
    }

    @Test
    fun `a battle that ended without a winner stops earning credit`() {
        val runner = player()
        val fled = startBattle(runner)
        damageTo(70)
        bossHealth(MAX_HEALTH)
        whenever(fled.ended).thenReturn(true)

        val winner = player()
        val battle = startBattle(winner)
        damageTo(0)
        win(battle, winner)

        assertEquals(mapOf(runner.id() to 30.0, winner.id() to 100.0), defeats.single().toMap())
    }

    @Test
    fun `damage table is cleared after the defeat`() {
        val player = player()
        val battle = startBattle(player)

        damageTo(0)
        win(battle, player)

        assertEquals(1, defeats.single().size)
        assertTrue(BossAggroManager.getTopDamagers(boss).isEmpty())
    }

    @Test
    fun `boss killed outside a battle pays the reward`() {
        val player = player()
        hitInOverworld(player, 100.0)

        faint()

        assertEquals(listOf(listOf(player.id() to 100.0)), defeats)
        assertEquals(listOf(player.id()), rewarded)
        assertTrue(BossAggroManager.getTopDamagers(boss).isEmpty())
    }

    @Test
    fun `boss killed outside a battle is left to drop its loot`() {
        hitInOverworld(player(), 100.0)

        faint()

        assertEquals(1, defeats.size)
        verify(boss, never()).discard()
    }

    @Test
    fun `boss that faints in a won battle is defeated once`() {
        val player = player()
        val battle = startBattle(player)

        damageTo(0)
        faint()
        win(battle, player)
        BossDefeatListener.tick()

        assertEquals(1, defeats.size)
        assertEquals(listOf(player.id()), rewarded)
    }

    @Test
    fun `boss killed from outside during a battle pays the reward when the battle ends without a winner`() {
        val outsider = player()
        val battle = startBattle(player())
        hitInOverworld(outsider, 100.0)

        faint()
        assertTrue(defeats.isEmpty())
        whenever(battle.ended).thenReturn(true)
        BossDefeatListener.tick()
        BossDefeatListener.tick()

        assertEquals(1, defeats.size)
        assertTrue(outsider.id() in rewarded)
    }

    @Test
    fun `battle stopped before the next tick still credits the last hit`() {
        val player = player()
        val battle = startBattle(player)

        damageTo(60)
        faint()
        bossHealth(MAX_HEALTH)
        whenever(battle.ended).thenReturn(true)
        BossDefeatListener.tick()

        assertEquals(listOf(listOf(player.id() to 100.0)), defeats)
        assertEquals(listOf(player.id()), rewarded)
    }

    @Test
    fun `boss that faints again after its battle was stopped is defeated once`() {
        val player = player()
        val battle = startBattle(player)

        damageTo(0)
        faint()
        bossHealth(MAX_HEALTH)
        whenever(battle.ended).thenReturn(true)
        BossDefeatListener.tick()
        faint()

        assertEquals(listOf(listOf(player.id() to 100.0)), defeats)
        assertEquals(listOf(player.id()), rewarded)
    }

    @Test
    fun `boss healed while it dies outside a battle is defeated once`() {
        val player = player()
        hitInOverworld(player, 100.0)

        faint()
        bossHealth(MAX_HEALTH)
        hitInOverworld(player, 100.0)
        faint()

        assertEquals(listOf(listOf(player.id() to 100.0)), defeats)
        assertEquals(listOf(player.id()), rewarded)
    }

    @Test
    fun `fainting of an ordinary Pokemon is not a defeat`() {
        whenever(boss.tags).thenReturn(mutableSetOf())

        faint()

        assertTrue(defeats.isEmpty())
    }

    private fun recordPhases(vararg thresholds: Float): List<String> {
        val log = mutableListOf<String>()
        BossPhaseManager.registerPhases(boss.uuid, thresholds.map { threshold -> BossPhase(threshold, { log.add("phase $threshold") }) })
        BossRewardManager.createPool(boss.tags.first { it.startsWith("lux_boss_id:") }.removePrefix("lux_boss_id:")) {
            participationReward { log.add("reward") }
        }
        return log
    }

    @Test
    fun `boss knocked out in one hit runs all of its phases before the defeat`() {
        val log = recordPhases(0.75f, 0.5f, 0.25f)
        val player = player()
        val battle = startBattle(player)

        damageTo(0)
        faint()
        win(battle, player)

        assertEquals(listOf("phase 0.75", "phase 0.5", "phase 0.25", "reward"), log)
    }

    @Test
    fun `boss killed in one hit outside a battle runs all of its phases before the defeat`() {
        val log = recordPhases(0.75f, 0.5f)
        hitInOverworld(player(), 100.0)

        faint()

        assertEquals(listOf("phase 0.75", "phase 0.5", "reward"), log)
    }

    @Test
    fun `Pokemon with phases that is not tagged as a boss runs them when it faints`() {
        val log = recordPhases(0.5f)
        whenever(boss.tags).thenReturn(mutableSetOf())

        faint()

        assertEquals(listOf("phase 0.5"), log)
        assertTrue(defeats.isEmpty())
    }

    @Test
    fun `phase reached before the knockout does not run again`() {
        val log = recordPhases(0.75f, 0.25f)
        BossPhaseManager.evaluatePhases(boss, 0.5f)
        assertEquals(1, log.size)

        startBattle(player())
        faint()

        assertEquals(2, log.size)
    }

    @Test
    fun `failing phase does not stop the other phases or the defeat`() {
        val log = mutableListOf<String>()
        BossPhaseManager.registerPhases(
            boss.uuid,
            listOf(
                BossPhase(0.75f, { error("broken phase") }),
                BossPhase(0.5f, { log.add("phase") })
            )
        )
        hitInOverworld(player(), 100.0)

        faint()

        assertEquals(listOf("phase"), log)
        assertEquals(1, defeats.size)
    }

    @Test
    fun `defeated boss no longer has phases`() {
        val log = recordPhases(0.5f)
        val player = player()
        val battle = startBattle(player)

        damageTo(0)
        win(battle, player)
        BossPhaseManager.evaluatePhases(boss, 0f)

        assertEquals(listOf("reward"), log)
    }

    @Test
    fun `failing defeat listener does not stop the reward or the cleanup`() {
        listenerFails = true
        val player = player()
        val battle = startBattle(player)

        damageTo(0)
        win(battle, player)

        assertEquals(1, defeats.size)
        assertEquals(listOf(player.id()), rewarded)
        assertTrue(BossAggroManager.getTopDamagers(boss).isEmpty())
        verify(boss).discard()
    }

    @Test
    fun `failing reward does not stop the rewards of other players`() {
        val first = player()
        val second = player()
        BossRewardManager.createPool(boss.tags.first { it.startsWith("lux_boss_id:") }.removePrefix("lux_boss_id:")) {
            topDamager(1) { throw IOException("broken reward") }
            participationReward { rewarded.add(it.uuid) }
        }
        val battle = startBattle(first, second)

        damageTo(0)
        win(battle, first, second)

        assertEquals(setOf(first.id(), second.id()), rewarded.toSet())
    }

    @Test
    fun `a battle defeat hook stops after unsubscribe`() {
        val calls = mutableListOf<Pair<PokemonEntity, PokemonBattle>>()
        val subscription = BossDefeatListener.onBossDefeated { entity, _, battle -> calls.add(entity to battle) }
        val player = player()

        val first = startBattle(player)
        win(first, player)
        subscription.unsubscribe()
        win(startBattle(player), player)

        assertEquals(listOf(boss to first), calls)
    }
}
