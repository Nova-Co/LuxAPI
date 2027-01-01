# Cobblemon

[All guides](../README.md#guides)

The module starts with LuxAPI when Cobblemon is installed. Without Cobblemon the rest of LuxAPI still works, so your mod can treat it as optional as long as it does not use these classes then.

```kotlin
PokemonPropertyManager.setIV(pokemon, Stats.SPEED, 31)
pokemon.setNature("adamant")

luxPlayer.depositPokemonToPC(partySlot = 1)
luxPlayer.withdrawPokemonFromPC(box = 0, slot = 0, toPartySlot = 1)

val shinies = luxPlayer.getShinyPokemonInPC()
```

```kotlin
AreaSpawnManager.registerArea(
    SpawnArea(
        dimension = Level.OVERWORLD,
        region = Cuboid(Vector3D(0.0, 64.0, 0.0), Vector3D(50.0, 80.0, 50.0)),
        weightMultiplier = 0.0F
    )
)

SpawnInterceptor.onPokemonSpawn { event ->
    if (event.species == "Mewtwo") event.cancel()
}

PokeballManager.onCatchRate { event -> event.catchRate *= 1.5F }
```

Every event hook, such as these two, `BossHooks` and the ones under [Control hooks](#control-hooks), returns a subscription and takes an optional `Priority`. For a Cobblemon event without a hook, `subscribeSafely` gives you the same:

```kotlin
val subscription = CobblemonEvents.POKEMON_HEALED.subscribeSafely(Priority.HIGH) { event ->
    logger.info("Healed ${event.pokemon.species.name}")
}

subscription.unsubscribe()
```

If your listener throws, the exception is logged and does not reach Cobblemon. An event that can be canceled is then canceled, so a broken check blocks the action instead of allowing it. A boss reward goes ahead anyway, and so do the few Cobblemon events where a cancel does harm, such as a send out or a held item change. The KDoc of `subscribeSafely` lists them.

## Bosses

A boss bar makes a wild Pokemon a boss, and players within 50 blocks see it. Without one, add the tag `lux_is_boss` yourself.

```kotlin
BossHooks.onBossDefeated { event ->
    event.topDamagers.forEach { (playerId, damage) -> reward(playerId, damage) }
}

val boss = WildPokemonBuilder("charizard")
    .level(80)
    .bossBar("&cRaid Charizard")
    .addPhase(0.5F) { entity -> PokemonEffects.playCry(entity) }
    .spawn(serverLevel, position)

if (boss != null) LuxBattleBuilder(luxPlayer).startAgainstWild(boss)
```

Damage outside battle also lowers the health the boss has in its next battle, and it can start a phase. Players can therefore weaken or kill a boss without a battle. Add `.invulnerable()` to the builder to prevent that.

`.customMaxHealth(500.0)` sets how much damage a Pokemon takes outside battle before it dies, from 1 to 1024. Its health in battle still comes from its level, IVs and EVs, and a boss loses the same share of both: 50 of 500 damage takes 10% of its battle health.

A boss keeps its health, boss bar and phases when its chunk unloads and loads again. After a server restart, the health and the boss bar return but the phases do not. Register them again with `BossPhaseManager.registerPhases`.

`BossHooks.onBossDefeated` runs for bosses defeated in battle and for bosses killed outside it. Register it once, when your mod starts.

Bosses cannot be caught, in or out of battle. A ball thrown in battle still uses the player's turn. LuxAPI sends no message, so add your own with `UncatchableManager.onCaptureBlocked`:

```kotlin
UncatchableManager.onCaptureBlocked = { player, _ ->
    player.sendSystemMessage(Component.literal("This boss cannot be caught."))
}
```

To show who deals the most damage, create a scoreboard with the ID `raid_<boss UUID>`. The text and the number of lines are yours to choose, once for the whole server. LuxAPI removes the scoreboard, and the minions of the boss, when the boss is defeated or despawns:

```kotlin
BossDamageListener.scoreboardLines = 3
BossDamageListener.scoreboardLineFormat = BossScoreboardLineFormat { _, rank, playerName, damage ->
    "&b#$rank &f${playerName ?: "offline"} &7${damage.toInt()}"
}

ScoreboardManager.getOrCreateScoreboard("raid_${boss.uuid}", TextUtils.format("&cRaid")).showTo(serverPlayer)
BossMinionManager.summonMinions(boss, "species=zubat level=15", amount = 4, scale = 0.6f)
```

> [!WARNING]
> Do not call Cobblemon's own `BattleBuilder.pve` in the same tick you add a Pokemon to the world yourself. The battle can freeze on its first turn. `startAgainstWild` is safe.

## Battle results

`tryStartAgainstWild`, `tryStartAgainstPlayer` and `tryStartAgainstNPC` return Cobblemon's `BattleStartResult`, which holds the battle or the errors. No battle starts while a player or the target is already in one. They send nothing to the player, so you decide what to say:

```kotlin
val result = LuxBattleBuilder(luxPlayer).tryStartAgainstNPC(npc)
if (result is ErroredBattleStart) {
    result.errors.forEach { error -> player.sendSystemMessage(error.getMessageFor(player)) }
}
```

`BattleManager.runTurnSafely` does the same for a turn that throws: it stops the battle and returns `TurnResult.Failed` with the exception.

## Prices

LuxAPI has no price formula of its own. Write one and register it once, when your mod starts:

```kotlin
object MyAppraiser : PokemonAppraiser {
    override fun appraise(playerUuid: UUID, pokemon: Pokemon, currentPrice: Double): Double {
        var price = currentPrice
        if (pokemon.isLegendary()) price *= 10.0
        if (pokemon.shiny) price *= 5.0
        return price * (1.0 + pokemon.getIVPercentage() / 100.0)
    }
}

LuxPokemonEconomy.registerAppraiser(MyAppraiser)
val worth = LuxPokemonEconomy.evaluatePokemonWorth(playerId, pokemon, basePrice = 100.0)
```

## Trade listings

> [!NOTE]
> The trade system only gets fixes, no new features. In 2.0 it moves to its own optional module.

`GlobalTradeManager` needs an `EconomyService`. Listings are kept in the world save. When you write an `EconomyService`, override the `UUID` versions of `getBalance` and `withdraw` too. Without them, those calls only work for online players.

```kotlin
GlobalTradeManager.listPokemon(seller, pokemon, price = 500.0)

val listing = GlobalTradeManager.getActiveListings().first()
GlobalTradeManager.purchaseListing(buyer, listing.listingId)
    .ifSuccessful { bought -> buyer.sendMessage("You bought ${bought.species.name}.") }
    .ifFailed { reason -> buyer.sendMessage(reason) }
```

`listPokemon` returns `false` when the price is not a finite number above zero. If the seller cannot be paid, the buyer is refunded and the listing stays for sale.

## Control hooks

<details>
<summary><b>All control hooks</b></summary>

| Hook | The listener can |
|---|---|
| `BattleInterceptor.onBattleEnded` | read the result |
| `PokeballManager.onCatchRate` | change the catch rate |
| `PokemonInterceptor.onShinyChance` | change the shiny rate ("1 in N", lower is shinier, 0 or less is never shiny) |
| `PokemonInterceptor.onExperienceGain` | change the amount or cancel |
| `PokemonInterceptor.onEvGain` | change the amount or cancel |
| `PokemonInterceptor.onRelease` | cancel |
| `PokemonInterceptor.onSendOut` | cancel |
| `PokemonInterceptor.onHeldItemChange` | change the items |

NPC `onBattleEnd` callbacks receive `VICTORY`, `DEFEAT`, `FLED` (the player forfeited) or `DRAW` (the battle was stopped, for example by a disconnect). They run on the server thread one tick after the battle closes.

> [!WARNING]
> Do not cancel `onSendOut` for a switch during a battle. Cobblemon waits for the send out, so the battle hangs until it is stopped.
>
> Do not cancel `onHeldItemChange` at all. Cobblemon gives the player's own stack back to them, which loses or duplicates items.

</details>
