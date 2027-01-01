<div align="center">

# LuxAPI

A Kotlin API for writing [Cobblemon](https://cobblemon.com/) mods and sidemods.

Players, commands, GUIs and data work the same way on Fabric, NeoForge and Bukkit.

[![Build](https://github.com/Nova-Co/LuxAPI/actions/workflows/build.yml/badge.svg)](https://github.com/Nova-Co/LuxAPI/actions/workflows/build.yml)
[![Codacy Badge](https://app.codacy.com/project/badge/Grade/4b03f29fdb4f4e278523332a0861fef8)](https://app.codacy.com/gh/Nova-Co/LuxAPI/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_grade)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-green)
![Cobblemon 1.8.4](https://img.shields.io/badge/Cobblemon-1.8.4-red)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Kotlin 2.1.10](https://img.shields.io/badge/Kotlin-2.1.10-blueviolet)

[Features](#features) · [Modules](#modules) · [Installation](#installation) · [Quick start](#quick-start) · [Guides](#guides) · [Status](#project-status)

<img src=".github/assets/luxapi-promo.webp" width="960" alt="Animation: a player types a LuxAPI raid command on a laptop, runs /raid in Minecraft, picks Charizard from the Raid Night menu, and the boss spawns in a burst of particles with a boss bar">

<sub>Rendered animation, not gameplay footage. Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.<br>Charizard model and particle effects by <a href="https://cobblemon.com/">Cobblemon</a>, licensed for non-commercial use and adapted for this animation.</sub>

</div>

LuxAPI is a library. Players don't install it: you build your mod against it and bundle the modules you use into your own jar.

```kotlin
@Command(name = "heal", permission = "mymod.heal")
class HealCommand {

    @SubCommand("")
    fun heal(player: LuxPlayer) {
        player.sendMessage("&aYour team is ready.")
        player.playSound("minecraft:entity.player.levelup")
    }
}
```

This command class runs unchanged on all three platforms.

## Features

**Cobblemon**

| | |
|---|---|
| World bosses | Custom wild Pokémon, boss bar and scoreboard sync, damage tracking, phases, minions, reward events |
| Dialogue and NPCs | Multi-page dialogue trees with choices and input, custom speakers, NPC battles |
| Battles | Start wild, player and NPC battles, set rules, react to health thresholds |
| Storage | Party and PC moves through Cobblemon's own sync, validated IV, EV, nature and held item edits |
| Spawning | Swarms, region spawn rules, natural spawn hooks |
| Control hooks | Catch rate, shiny rate, experience, EVs, release, send out, held items |
| Economy and effects | Pokémon pricing, particles, sounds, animations |

**All platforms**

| | |
|---|---|
| Commands | Annotation based, with suggestions, permissions and async support |
| GUIs | Chest menus with panes, pages and ready-made confirm, select and number screens |
| Players | Teleport, titles, action bar, sounds, inventory snapshots, `&` and hex colors |
| Data | Save plain Kotlin classes to SQLite, H2, MySQL, MariaDB or Redis |
| Config | YAML files as Kotlin classes, with rules, migrations and safe reload |
| Rules | Conditions such as `level > 50 and biome == plains`, with your own variables |
| Discord | Webhooks and slash commands |

## Modules

Everything is optional except `commons`.

| Module | Use it for | Platform |
|---|---|---|
| `commons` | Commands, scheduler, GUIs, permissions, service contracts, webhooks, i18n, math and text | Any |
| `core` | Brigadier bridge, `ItemBuilder`, boss bars, scoreboards, particles, sounds, loot | Fabric, NeoForge |
| `fabric` | Platform bootstrap | Fabric |
| `neoforge` | Platform bootstrap | NeoForge |
| `bukkit` | Platform layer, shaded into your plugin | Bukkit, Spigot, Paper |
| `cobblemon` | Cobblemon hooks and frameworks | Fabric, NeoForge |
| `database` | `LuxDatabase` and `Attributes` | Any |
| `discord` | Slash command bot | Any |
| `economy` | The economy contract, run by the standalone `LuxEcoCore` plugin | Bukkit |
| `testing` | Fake server, players, scheduler and GUIs for your unit tests. Never goes into your jar | Any |

## Installation

**Requirements:** Java 21 and Minecraft 1.21.1. The `cobblemon` module targets Cobblemon 1.8.4.

LuxAPI is on Maven Central under `io.github.nova-co`. This page describes `1.11.0`, which is not released yet. Until it is, use one of these:

- **Released version:** depend on `1.10.0`. Some features on this page are not in it.
- **This version:** run `./gradlew publishToMavenLocal` in this repository and add `mavenLocal()` to your repositories.

### Mods (Fabric and NeoForge)

Put the LuxAPI jars into your jar as they are, with the `include` of Loom or Architectury Loom. The loader then keeps one copy of LuxAPI for all mods on the server. [`examples/daily-reward`](examples/daily-reward) is a complete mod for both loaders that does this.

> **Test with the finished jar** in the `mods` folder of a server. On NeoForge, `runServer` and `runClient` do not find LuxAPI with this setup.

> **Do not unpack LuxAPI into your jar** with a shading plugin. On NeoForge the server does not start as soon as two mods do that. Nesting the jars on NeoForge needs LuxAPI 1.11.0 or newer.

LuxAPI needs these libraries, and `include` does not add them by itself:

```groovy
def luxLibraries = [
        'org.spongepowered:configurate-yaml:4.1.2',
        'org.spongepowered:configurate-core:4.1.2',
        'org.yaml:snakeyaml:1.28',
        'io.leangen.geantyref:geantyref:1.3.15',
        'com.zaxxer:HikariCP:5.1.0',
        'org.xerial:sqlite-jdbc:3.45.1.0'
]
```

<details open>
<summary><b>Fabric</b></summary>

```groovy
dependencies {
    modImplementation("io.github.nova-co:fabric:1.11.0") { transitive = false }
    implementation("io.github.nova-co:core:1.11.0:official") { transitive = false }
    implementation("io.github.nova-co:cobblemon:1.11.0:official") { transitive = false }
    implementation("io.github.nova-co:commons:1.11.0") { transitive = false }
    implementation("io.github.nova-co:database:1.11.0") { transitive = false }

    include "io.github.nova-co:fabric:1.11.0"
    include "io.github.nova-co:core:1.11.0"
    include "io.github.nova-co:cobblemon:1.11.0"
    include "io.github.nova-co:commons:1.11.0"
    include "io.github.nova-co:database:1.11.0"

    luxLibraries.each {
        implementation it
        include it
    }
}
```

You compile against the `official` jars of `core` and `cobblemon`, but nest the ones without a classifier: those have the class names that Fabric uses at runtime.

</details>

<details>
<summary><b>NeoForge</b></summary>

```groovy
dependencies {
    modImplementation("io.github.nova-co:neoforge:1.11.0") { transitive = false }
    implementation("io.github.nova-co:core:1.11.0:official") { transitive = false }
    implementation("io.github.nova-co:cobblemon:1.11.0:official") { transitive = false }
    implementation("io.github.nova-co:commons:1.11.0") { transitive = false }
    implementation("io.github.nova-co:database:1.11.0") { transitive = false }

    include "io.github.nova-co:neoforge:1.11.0"
    include "io.github.nova-co:core:1.11.0:official"
    include "io.github.nova-co:cobblemon:1.11.0:official"
    include "io.github.nova-co:commons:1.11.0"
    include "io.github.nova-co:database:1.11.0"

    luxLibraries.each {
        implementation it
        include it
    }
}
```

</details>

<details>
<summary><b>Details: what goes into the jar</b></summary>

| Nested | Fabric | NeoForge |
|---|---|---|
| `commons`, `database` | yes | yes |
| `core`, `cobblemon` | the default jar | the `official` jar |
| Platform module | `fabric`, which brings `fabric-permissions-api` | `neoforge` |
| `configurate-yaml`, `configurate-core`, `snakeyaml`, `geantyref` | yes | yes |
| `HikariCP`, `sqlite-jdbc` | yes | yes |

- Leave out Kotlin, Gson, SLF4J and Fabric API. The game or other mods bring them.
- A mod without saved data can leave out `database`, `HikariCP` and `sqlite-jdbc`. That saves about 13 MB.
- If several mods nest different versions of LuxAPI, the newest one is used for all of them.

</details>

### Plugins (Bukkit)

```groovy
dependencies {
    implementation "io.github.nova-co:commons:1.11.0"
    implementation "io.github.nova-co:bukkit:1.11.0"
}
```

Shade both into your plugin jar.

## Quick start

### 1. Start LuxAPI

<details>
<summary><b>Fabric</b></summary>

LuxAPI starts by itself. Declare your setup class under `luxapi:init` in your `fabric.mod.json`:

```json
{
  "entrypoints": {
    "luxapi:init": [
      "com.example.mymod.MyModInit"
    ]
  }
}
```

<details>
<summary>If your mod still unpacks LuxAPI into its jar</summary>

Fabric then reads your `fabric.mod.json` and not the one from LuxAPI, so it needs two more lines:

```json
{
  "jars": [{ "file": "META-INF/jars/fabric-permissions-api-0.3.1.jar" }],
  "entrypoints": {
    "main": ["com.novaco.luxapi.fabric.LuxFabricInitializer"]
  }
}
```

`main` starts LuxAPI. Several mods may list it. `jars` loads `fabric-permissions-api`. Without it, and with no other mod providing that API, permission checks use operator levels only.

</details>

</details>

<details>
<summary><b>NeoForge</b></summary>

LuxAPI starts by itself, right after the constructor of your mod. It finds your `InitializationTask` classes without any manifest entry. Each needs a no-argument constructor.

If you need the scheduler, GUIs or commands inside the constructor, make `LuxNeoForgeInitializer(modEventBus)` its first line. Starting LuxAPI twice does nothing.

</details>

<details>
<summary><b>Bukkit</b></summary>

```kotlin
class MyPlugin : JavaPlugin() {
    override fun onEnable() {
        LuxBukkitBridge.initialize(this, initPackage = "com.example.myplugin.init")
    }
}
```

Every `InitializationTask` under `initPackage` runs automatically. PlaceholderAPI is optional: the `%lux_...%` placeholders are registered only when it is installed.

</details>

### 2. Add your setup

```kotlin
class MyModInit : InitializationTask {
    override fun run() {
        LuxFabricInitializer.commandManager.register(HealCommand())
    }
}
```

On NeoForge use `LuxNeoForgeInitializer.commandManager`. On Bukkit use `BukkitCommandManager(plugin)`.

## Guides

### Players

Almost every API takes a `LuxPlayer`, the same type on every platform.

```kotlin
val player: LuxPlayer? = PlayerManager.getPlayer(uuid)
```

```kotlin
fun startRound(player: LuxPlayer) {
    val saved = player.saveInventory()
    player.setMetadata("inventory", saved)

    player.teleport(Location("minecraft:overworld", 0.5, 80.0, 0.5, yaw = 90f))
    player.sendTitle("Ready", "Go!", fadeIn = 5, stay = 40, fadeOut = 5)
    player.sendActionBar("Round 1")
}

fun endRound(player: LuxPlayer) {
    player.getMeta<InventorySnapshot>("inventory")?.let(player::restoreInventory)
    player.runCommand("spawn")
}
```

Messages, titles and sounds work from any thread. Everything else must run on the main thread.

Listen to players joining, leaving and chatting with `EventBus`:

```kotlin
val subscription = EventBus.subscribe<PlayerQuitEvent> { event -> println("${event.player.name} left") }

subscription.unsubscribe()
```

For several listeners in one class, put `@Subscribe` on methods with the event as their only parameter, and call `EventBus.register(listener)`.

<details>
<summary><b>Details: platform player, inventory snapshots, colors</b></summary>

- `LuxPlayer.handle` is the platform player (`ServerPlayer`, or `Player` on Bukkit). Read it again when you need it instead of keeping it: Minecraft creates a new `ServerPlayer` on respawn. The `LuxPlayer` itself can be kept while the player is online.
- `teleport` returns false for an unknown world or a cancelled teleport. Use `player.teleport(other)` to go to another player.
- `runCommand` runs as the player, with the player's own permissions.
- `restoreInventory` replaces the whole inventory (main slots, armour, offhand). A damaged snapshot throws `IllegalArgumentException` and changes nothing. A snapshot from Fabric or NeoForge cannot be restored on Bukkit, nor the other way round.
- `freeSlots` is the number of empty main inventory slots. Check it before giving items.
- Metadata is gone when the player leaves. To keep a snapshot for longer, store `saved.data` with `Attributes`.
- Messages, titles, action bars, kick reasons and GUI texts understand `&` codes and `&#RRGGBB`. An `&` that does not start a code is kept, so "Fish & Chips" is safe. In "R&D" the `&D` is a code: write "R & D". Call `stripColors()` on text typed by players.

</details>

### Commands

```kotlin
@Command(name = "shop", aliases = ["store"], permission = "mymod.shop")
class ShopCommand {

    @SubCommand("")
    fun open(player: LuxPlayer) = player.sendMessage("Welcome!")

    @SubCommand("give", permission = "mymod.shop.give", description = "Give tokens to a player")
    fun give(
        sender: CommandSender,
        @Arg("player", default = "@s") target: LuxPlayer,
        @Arg("amount", default = "1") amount: Int,
        @Arg("reason", optional = true, greedy = true) reason: String?
    ) {
        sender.sendMessage("${target.name} received $amount. ${reason.orEmpty()}")
    }

    @Async
    @SubCommand("stats reload", aliases = ["refresh"])
    fun reload(sender: CommandSender) { }
}
```

<details>
<summary><b>Details: arguments, suggestions, grouping, translations</b></summary>

- **Sender:** the first parameter. `LuxPlayer` for player-only commands, `CommandSender` to allow the console too.
- **Arguments:** `Int`, `Long`, `Double`, `Float`, `Boolean`, `String`, enums, `LuxPlayer`, `OfflinePlayer` and the platform's own player type. Add your own type with `InjectorRegistry.register`. Without `@Arg` an argument is required.
- **Offline players:** an `OfflinePlayer` argument accepts everyone who joined since the server started. To find players after a restart too, register your own `PlayerLookupService` with `ServiceManager.register`.
- **Typing:** `"two words"` counts as one argument and `@s` means the sender. Wrong, missing or extra arguments show the usage line.
- **Suggestions:** `@TabComplete(OtherPlayers::class)` suggests everyone online except the sender. For your own list, implement `TabHandler`.
- **Nested names:** put spaces in the name (`"stats reload"`). The longest matching name wins, and `""` runs when no sub-command is typed.
- **Permissions:** a sender does not see commands, sub-commands or suggestions they may not use.
- **`@Async`:** arguments are read on the main thread and the method runs off it. Go back with `LuxAPI.getScheduler().run { }` before touching players or worlds.
- **Translations:** add `luxapi.command.*` keys to your language files. The keys are listed in `CommandMessages`.

Split a large command over several classes by putting `@SubCommand` on the class:

```kotlin
@SubCommand("npc", permission = "mymod.shop.npc")
class NpcCommands {
    @SubCommand("edit")
    fun edit(sender: CommandSender, @Arg("name") name: String) { }
}

commandManager.register(ShopCommand(), NpcCommands())
```

</details>

### GUIs

```kotlin
gui("Shop", rows = 6) {
    border(item("black_stained_glass_pane"))
    pane(x = 1, y = 1, width = 7, height = 4) {
        pages(products) { product ->
            item(product.icon, product.name) { event -> buy(event.player, product) }.singleClick()
        }
    }
    nextButton(53, item("arrow", "Next"))
    previousButton(45, item("arrow", "Previous"))
    onClose { player -> save(player) }
}.open(player)
```

Ready-made screens:

```kotlin
GuiScreens.confirm(player, "Sell this Pokémon?", onCancel = { menu.open(it) }) { sell(it) }

GuiScreens.number(player, "How many?", initial = 1, range = 1..64) { buyer, amount -> buy(buyer, amount) }

GuiScreens.selectOne(player, "Choose a warp", warps, { item("ender_pearl", it.name) }) { traveller, warp ->
    warp.teleport(traveller)
}
```

<details>
<summary><b>Details: slots, pages, click protection</b></summary>

- Slots count from 0, left to right and top to bottom. A `pane` has its own coordinates and can hold more panes. A pane with `pages` cannot overlap another one with `pages`.
- Pages belong to each viewer, and the next and previous buttons work by themselves. The list passed to `pages` is read again on every page change and `refresh(player)`.
- To move between GUIs, call `open` on the next one without closing the current one. The cursor stays where it is.
- `onClose` runs once per viewer. You may open another GUI from it; it appears on the next tick.
- Items stay in the GUI unless a click handler sets `event.isCancelled = false`.
- `confirm`, `selectOne`, `selectMany`, `number` and `toggle` count an unanswered question as cancelling. Pass a `ScreenButtons` to translate or restyle their buttons.
- `LuxAPI.createMenu()` and `LuxAPI.createPaginatedMenu()` return the plain builders for chained calls.

| Call | Effect |
|---|---|
| `.cooldown(1000)` | Ignores more clicks from the same player for 1000 ms |
| `.singleClick()` | Runs once per player until they open the GUI again |
| `.async()` | Runs the handler off the main thread |

</details>

### Scheduler

```kotlin
LuxAPI.getScheduler().runLater(20L) { println("Runs 1 second later") }
LuxAPI.getScheduler().runRepeating(0L, 20L) { println("Runs every second") }
```

### Permissions

```kotlin
if (LuxPermissions.has(sender, "mymod.heal.others")) { }
```

The installed permission provider (for example LuckPerms) is asked first. If it has no opinion, the operator level applies: 4 for players, 2 for console and command blocks. A blank node or a failing checker is denied.

<details>
<summary><b>Details: per-platform backends and custom checkers</b></summary>

| Platform | Backend | Notes |
|---|---|---|
| Fabric | `fabric-permissions-api` (comes with the nested `fabric` jar. If you unpack LuxAPI, see [Start LuxAPI](#1-start-luxapi)) | Provider rules apply to players, console and command blocks |
| NeoForge | `PermissionAPI` | Console and command blocks use operator level 2 |
| Bukkit | `hasPermission` | Honours any installed permission plugin |

On NeoForge, nodes can only be added while the server initializes its permission handler. LuxAPI collects every `permission` on `@Command` and `@SubCommand` at registration, so register commands during mod startup. An undeclared node falls back to the operator level and logs one warning.

To use your own backend, register it before your commands are created:

```kotlin
class MyChecker : PermissionChecker {
    override fun has(sender: CommandSender, node: String): Boolean = false
    override fun declare(node: String) { }
}

ServiceManager.register(PermissionChecker::class.java, MyChecker())
```

</details>

### Items and Brigadier (`core`)

```kotlin
val stack = ItemBuilder(Items.NETHER_STAR)
    .name("&bLegendary Core")
    .lore("&7Right-click to activate")
    .customModelData(1001)
    .unbreakable()
    .build()

BrigadierCommandAdapter.register(dispatcher, "mymod", permission = "mymod.use") { sender, args ->
    sender.sendMessage("You ran mymod with args: ${args.joinToString(" ")}")
}
```

### Cobblemon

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

#### Bosses

A boss bar makes a wild Pokemon a boss, and players within 50 blocks see it. Without one, add the tag `lux_is_boss` yourself; its phases then only run when it is knocked out.

```kotlin
BossHooks.onBossDefeated { event ->
    event.topDamagers.forEach { (playerId, damage) -> reward(playerId, damage) }
}

val boss = WildPokemonBuilder("charizard")
    .level(80)
    .bossBar("Raid Charizard")
    .addPhase(0.5F) { entity -> PokemonEffects.playCry(entity) }
    .spawn(serverLevel, position)

if (boss != null) LuxBattleBuilder(luxPlayer).startAgainstWild(boss)
```

`BossHooks.onBossDefeated` runs for bosses defeated in battle and for bosses killed outside it. Register it once, when your mod starts.

Bosses cannot be caught, in or out of battle. A ball thrown in battle still uses the player's turn. LuxAPI sends no message, so add your own with `UncatchableManager.onCaptureBlocked`:

```kotlin
UncatchableManager.onCaptureBlocked = { player, _ ->
    player.sendSystemMessage(Component.literal("This boss cannot be caught."))
}
```

To show who deals the most damage, create a scoreboard with the ID `raid_<boss UUID>`. The text and the number of lines are yours to choose, once for the whole server:

```kotlin
BossDamageListener.scoreboardLines = 3
BossDamageListener.scoreboardLineFormat = BossScoreboardLineFormat { _, rank, playerName, damage ->
    "§b#$rank §f${playerName ?: "offline"} §7${damage.toInt()}"
}

ScoreboardManager.getOrCreateScoreboard("raid_${boss.uuid}", Component.literal("Raid")).showTo(serverPlayer)
BossMinionManager.summonMinions(boss, "species=zubat level=15", amount = 4, scale = 0.6f)
```

> [!WARNING]
> Do not call Cobblemon's own `BattleBuilder.pve` in the same tick you add a Pokemon to the world yourself. The battle can freeze on its first turn. `startAgainstWild` is safe.

#### Battle results

`tryStartAgainstWild`, `tryStartAgainstPlayer` and `tryStartAgainstNPC` return Cobblemon's `BattleStartResult`, which holds the battle or the errors. No battle starts while a player or the target is already in one. They send nothing to the player, so you decide what to say:

```kotlin
val result = LuxBattleBuilder(luxPlayer).tryStartAgainstNPC(npc)
if (result is ErroredBattleStart) {
    result.errors.forEach { error -> player.sendSystemMessage(error.getMessageFor(player)) }
}
```

`BattleManager.runTurnSafely` does the same for a turn that throws: it stops the battle and returns `TurnResult.Failed` with the exception.

#### Prices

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

#### Trade listings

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

#### Control hooks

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

### Config files

```kotlin
@Config("shop.yml")
class ShopConfig : LuxConfig() {
    @Comment("How many items a player can buy at once")
    @Range(min = 1.0, max = 64.0)
    var stackLimit: Int = 16

    @NotBlank
    var title: String = "Shop"

    @Pattern("[a-z_]+")
    var currency: String = "coins"
}

val config = ConfigService.load(ShopConfig::class.java, dataFolder)

config.onReload { rebuildMenu() }
if (!config.tryReload()) sender.sendMessage("The config has a mistake, see the log")
```

- The first load creates the file with the defaults. Field names become keys such as `stack-limit`.
- A file that breaks a rule is refused and stays as it was. The error names the file, the key and the value.
- `tryReload` keeps the old values if the file is refused. `reload` does too, but throws.
- A nested class needs `@ConfigSerializable`. Rules work in it as well.

<details>
<summary><b>Rules across fields, and files from older versions</b></summary>

Both are functions of your config class:

```kotlin
override fun validate() {
    require(minPrice <= maxPrice) { "min-price is above max-price" }
}

override fun migrations() = listOf(
    ConfigMigration(1, "rename name to title") { root ->
        root.node("title").set(root.node("name").raw())
        root.removeChild("name")
    }
)
```

- Each step runs once per file, from the lowest version up. The file keeps its version in the key `config-version`, and a file without it has version 0.
- The old file is kept beside the new one, for example as `shop.yml.v0.bak`.
- If a step throws, the config does not load and the file stays as it was.
- If you ship a default file with `@Config(resource = ...)`, write the current `config-version` in it.
- `root` is a node from Configurate. To write a step, add `compileOnly("org.spongepowered:configurate-yaml:4.1.2")` to your build. `@ConfigSerializable` comes from there too.

</details>

### Rules in config files

Server owners write a rule such as `level > 50 and biome == plains` in a config file, and you turn it into a function. You decide which variables a rule may use:

```kotlin
val shopRules = ConditionParser<ServerPlayer> {
    number("level") { it.experienceLevel }
    text("biome") { biomeOf(it) }
    flag("sneaking") { it.isShiftKeyDown }
}

@Config("shop.yml")
class ShopConfig : LuxConfig() {
    var legendaryShop: String = "level > 50 and biome == plains"

    override fun validate() {
        shopRules.parse(legendaryShop)
    }
}

val config = ConfigService.load(ShopConfig::class.java, dataFolder)
var canBuy = shopRules.parse(config.legendaryShop)
config.onReload { canBuy = shopRules.parse(config.legendaryShop) }

if (canBuy(player)) openShop(player)
```

- A mistake throws a `ConditionException` that names the problem and its position. Parsing in `validate` refuses the file, so a typo never reaches a player.
- Numbers compare with `==`, `!=`, `>`, `>=`, `<` and `<=`, and texts with `==` and `!=`. A flag stands alone: `sneaking` or `not sneaking`.
- `not` binds before `and`, and `and` before `or`. Use parentheses to group: `(sneaking or level > 5) and biome == plains`.
- Put a value with spaces in quotes: `biome == "dark forest"`. Upper and lower case are the same everywhere.
- A text variable that returns `null` has no value: `==` is false and `!=` is true.

`biomeOf` and `openShop` stand for your own code.

### Database

SQLite is the default and needs no setup.

```kotlin
if (!ServiceManager.has(DatabaseService::class.java)) {
    LuxDatabase.init(DatabaseConfig(), File(configFolder, "luxapi"))
}

data class Wallet(var coins: Long = 0, var gems: Int = 0)

val wallets = Attributes.player("mymod:wallet") { Wallet() }
    .onLoad { player, wallet -> player.sendMessage("You have ${wallet.coins} coins") }

wallets[player]?.let { it.coins += 50 }
wallets.edit(uuid) { coins += 100 }
wallets.read(uuid).thenAccept { println(it.coins) }
```

Fabric and NeoForge mods that nest LuxAPI share one copy of it, and so one database:

- Open it only if no other mod has, as above. A second `LuxDatabase.init(config, dataFolder)` closes the first database.
- Keep it in `config/luxapi`. Then it is the same file whichever mod starts first, and removing a mod loses nothing.
- Start every attribute id with the name of your mod.
- If mods open it with different settings, the first one wins.
- MySQL and MariaDB need their driver in your jar as well, see "Choosing a database".

A Bukkit plugin has its own copy of LuxAPI. It calls `LuxDatabase.init(DatabaseConfig(), dataFolder)` with its own data folder.

Reading and changing values:

- `wallets[player]` is for online players and is `null` while the data loads.
- `edit` and `read` work for anyone, online or offline. `edit` saves right away and is undone if the block throws.

Data shared by several players:

```kotlin
val guilds = Attributes.shared("mymod:guild", { player -> guildIdOf(player) }) { Guild() }

guilds[player]?.let { it.bank += 10 }
guilds.refresh(player)
```

<details>
<summary><b>Saving rules</b></summary>

- Values are saved when the player leaves, every 5 minutes if they changed (`Attributes.autoSaveTicks`), and when the server stops.
- Read and change values on the main thread. `onLoad`, `edit` and `read` already run there.
- If loading fails, the error is logged, the value stays `null`, and the stored data is not overwritten.
- Fields you add later start with their default. Use simple fields: numbers, text, `UUID`, lists, maps and other plain classes.
- On Bukkit, call `LuxDatabase.shutdown()` from `onDisable()`. If you create the `DatabaseService` yourself, keep it open until the server has stopped.

</details>

<details>
<summary><b>Changing saved data</b></summary>

A new field needs nothing. For any other change, such as a renamed field, add an upgrade step:

```kotlin
data class Wallet(var balance: Long = 0)

val wallets = Attributes.player("mymod:wallet", listOf(
    AttributeMigration(1, "rename coins") { json -> json.add("balance", json.remove("coins")) }
)) { Wallet() }
```

- Each value is upgraded when it loads, from the lowest version up. New values start at the highest version. `Attributes.shared` takes the same list.
- The version is stored in the JSON as `luxapi:version`. Keep old steps, and do not remove the list again: a value with a version does not load without it.
- If a step throws, the error is logged, the value stays `null`, and the stored data is not changed.
- Steps cannot be undone, and an older version of your mod cannot load newer data. Tell server owners to back up the database before they update.
- Steps work for classes and for maps with simple keys, not for lists and single values.
- `json` is a Gson `JsonObject`. Minecraft includes Gson. If your build does not find it, add `compileOnly("com.google.code.gson:gson:2.10.1")`.

</details>

<details>
<summary><b>Your own SQL tables</b></summary>

Use `PersistentAttribute` when data must be queried by column, for example for a ranking. Create its table with `MigrationRunner.register`, before you call `LuxDatabase.init`.

```kotlin
class PlayerWallet(uuid: UUID) : PersistentAttribute(uuid) {
    var coins: Long = 0

    override fun loadData(service: DatabaseService) {
        coins = service.query("SELECT coins FROM wallets WHERE uuid = ?").bind(uuid)
            .map { it.getLong("coins") }.executeOne() ?: 0
    }

    override fun saveData(service: DatabaseService) {
        service.update(
            "INSERT INTO wallets (uuid, coins) VALUES (?, ?) ON CONFLICT (uuid) DO UPDATE SET coins = excluded.coins"
        ).bind(uuid, coins).execute()
    }

    override fun onLoaded() { }
}

PersistentAttributes.registerAttribute(PlayerWallet::class.java)

val wallet = luxPlayer.getAttribute<PlayerWallet>()
```

- `ON CONFLICT` is for SQLite and needs `uuid` to be the primary key. H2 and MySQL use `ON DUPLICATE KEY UPDATE`.
- Do not use `REPLACE INTO` for a table that others reference: it deletes the row first, and with it every child row that uses `ON DELETE CASCADE`.
- On SQLite, foreign keys are off while a migration runs, so you can rebuild a table. `ON DELETE CASCADE` does nothing there. A migration that leaves broken references is rolled back.

To store other text by key, use the `DataStore` service from `commons`. `LuxDatabase.init` registers an SQL implementation, and you can register your own.

</details>

<details>
<summary><b>SQLite</b></summary>

- While the server runs, the newest data is in `lux_data.db-wal`, so do not copy the files then: the copy can be incomplete or broken. To back up, stop the server first, or run the SQL `VACUUM INTO 'backup.db'`, which is safe at any time.
- Keep the file on a local disk, not on a network drive.
- Reads run at the same time, and writes wait for each other. Inside a transaction, use the same connection for everything: a write on a second one waits for the first and fails after 10 seconds.
- Never relocate `org.sqlite` when you shade LuxAPI. Its native library only works under the original package name.

</details>

<details>
<summary><b>Choosing a database</b></summary>

Load `database.yml` so server owners can pick with `type`:

```kotlin
if (!ServiceManager.has(DatabaseService::class.java)) {
    val folder = File(configFolder, "luxapi")
    LuxDatabase.init(ConfigService.load(DatabaseConfig::class.java, folder), folder)
}
```

| `type` | Data is kept in | Add to your mod |
|---|---|---|
| `SQLITE` (default) | a local file | nothing |
| `H2` | a local file | `com.h2database:h2:2.6.260` |
| `MYSQL` | a server | `com.mysql:mysql-connector-j:9.3.0` |
| `MARIADB` | a server | `org.mariadb.jdbc:mariadb-java-client:3.3.3` |

Nest these jars with `include`, as in [Installation](#mods-fabric-and-neoforge). That is tested on a live server only for SQLite. If you shade LuxAPI into a Bukkit plugin, the MySQL and MariaDB drivers come along by themselves.

H2 and MySQL cannot undo a `CREATE TABLE` when a migration fails, so put each one in its own `Migration`.

`MYSQL` encrypts the connection when the server supports it, but does not check the certificate. MySQL 8 users with the default login (`caching_sha2_password`) need this, so leave TLS on in the server. A server that only offers TLS 1.0 or 1.1 cannot be used: turn on TLS 1.2, or turn TLS off. `MARIADB` does not encrypt.

Another database is described once and registered before `init`:

```kotlin
object PostgresDialect : DatabaseDialect("POSTGRESQL", "org.postgresql.Driver", "org.postgresql:postgresql") {
    override val createDataTable = super.createDataTable.replace("LONGTEXT", "TEXT")
    override val saveData = "INSERT INTO luxapi_data (namespace, data_key, data, updated_at) VALUES (?, ?, ?, ?) " +
        "ON CONFLICT (namespace, data_key) DO UPDATE SET data = EXCLUDED.data, updated_at = EXCLUDED.updated_at"

    override fun url(config: DatabaseConfig, dataFolder: File) =
        "jdbc:postgresql://${config.host}:${config.port}/${config.databaseName}"
}

DatabaseDialects.register(PostgresDialect)
```

</details>

<details>
<summary><b>Redis</b></summary>

Keep `Attributes` in Redis without changing the code that uses them. Add `redis.clients:jedis:8.1.0` to your mod, without its Gson and SLF4J, which Minecraft already has.

```kotlin
LuxDatabase.useRedis(ConfigService.load(RedisConfig::class.java, dataFolder))
```

- On Fabric and NeoForge this changes the storage for every mod that nests LuxAPI, so only one mod should call it.
- `PersistentAttribute` and migrations still need SQL. Call `LuxDatabase.init(...)` as well.
- Turn on Redis's append-only file and use the `noeviction` policy, or data can be lost on restart or when memory runs out.
- Do not let a player be on two servers that share data at the same moment: the server that saves last wins.

</details>

### Discord

Add `io.github.nova-co:discord:1.11.0` and `net.dv8tion:JDA:6.0.0-rc.5`.

```kotlin
@DiscordCommand(name = "ping", description = "Check the bot")
class PingCommand {

    @DiscordCommandHandler
    fun handle(event: SlashCommandInteractionEvent) {
        event.reply("Pong").queue()
    }
}

val commands = DiscordCommandManager().apply { register(PingCommand()) }
val bot = DiscordBot(ConfigService.load(DiscordConfig::class.java, dataFolder), commands)

bot.start()
```

`start()` blocks until the bot is connected, so call it off the main thread. Call `bot.shutdown()` when your mod stops. Keep the token in `discord.yml` private.

### Economy

`LuxEcoCore` is a small Bukkit plugin that holds one `LuxEconomyCore` provider. A bridge plugin connects it to a real economy, and other code reads it from `LuxEconomyManager`.

```groovy
dependencies {
    compileOnly "io.github.nova-co:economy:1.11.0"
}
```

> [!IMPORTANT]
> Use `compileOnly`. `LuxEcoCore` provides these classes at runtime, and a shaded copy is a different class from the one other plugins use. Add `depend: [LuxEC]` to your `plugin.yml`.

```kotlin
class VaultProvider(private val vault: Economy) : LuxEconomyCore {

    override fun getBalance(playerUuid: UUID) = vault.getBalance(Bukkit.getOfflinePlayer(playerUuid))

    override fun deposit(playerUuid: UUID, amount: Double) = CompletableFuture.completedFuture(
        vault.depositPlayer(Bukkit.getOfflinePlayer(playerUuid), amount).transactionSuccess()
    )

    override fun withdraw(playerUuid: UUID, amount: Double) = CompletableFuture.completedFuture(
        vault.withdrawPlayer(Bukkit.getOfflinePlayer(playerUuid), amount).transactionSuccess()
    )
}

LuxEconomyManager.registerProvider(VaultProvider(vault))

val balance = LuxEconomyManager.getProvider().getBalance(playerUuid)
```

### Testing your mod

`testing` gives your unit tests a fake server, so they need no Minecraft and run in milliseconds. It never goes into your mod's jar. The examples use JUnit 5.

```groovy
dependencies {
    testImplementation "io.github.nova-co:testing:1.11.0"
}
```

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

## Building from source

```bash
./gradlew build
./gradlew :cobblemon:test
./gradlew :fabric:runClient
./gradlew :neoforge:runServer
```

The build needs JDK 21. Point `JAVA_HOME` at it if your default is older.

## Project status

| Area | State |
|---|---|
| Core, commands, GUIs, players, data, config, rule conditions, Cobblemon coverage, testing support | Done |
| Live server checks for the newest GUI, data, command, player and Cobblemon work | In progress |
| More events | Planned |
| API reference, example mod, starter template | Planned |

[`TODO.md`](TODO.md) has the full roadmap and known gaps. [`CHANGELOG.md`](CHANGELOG.md) lists changes.

## Contributing

There's no formal process yet. If you have an idea, open an issue.

## License

[MIT](LICENSE) © 2026 Nova Co.

LuxAPI is an independent project and is not affiliated with Cobblemon, Mojang or Microsoft.
