# LuxAPI

**A Kotlin developer API for building Minecraft mods and sidemods on top of [Cobblemon](https://cobblemon.com/), across Fabric and NeoForge.**

LuxAPI wraps Cobblemon's internals — storage, spawning, battles, dialogue, NPCs — behind a small, ergonomic surface, so you can build features without reverse-engineering Cobblemon's source every time. The goal: give third-party mod developers a stable, well-documented layer instead of raw mod internals.

[![Build](https://github.com/Nova-Co/LuxAPI/actions/workflows/build.yml/badge.svg)](https://github.com/Nova-Co/LuxAPI/actions/workflows/build.yml)
[![Codacy Badge](https://app.codacy.com/project/badge/Grade/4b03f29fdb4f4e278523332a0861fef8)](https://app.codacy.com/gh/Nova-Co/LuxAPI/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_grade)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-green)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1.10-blueviolet)

---

## Table of contents

- [Who this is for](#who-this-is-for)
- [Modules](#modules)
- [What's in the box](#whats-in-the-box)
- [Requirements](#requirements)
- [Adding LuxAPI to your project](#adding-luxapi-to-your-project)
- [Core concept: `LuxPlayer`](#core-concept-luxplayer)
- [Quick start](#quick-start)
- [Usage by module](#usage-by-module)
- [Building & testing](#building--testing)
- [Project status](#project-status)
- [Contributing](#contributing)
- [License](#license)

## Who this is for

You're building a Minecraft mod or a Cobblemon sidemod and don't want to write yet another command framework, GUI builder, or Cobblemon storage-sync workaround from scratch. LuxAPI is a `compileOnly`/`implementation` dependency you build against — **not a standalone mod players install by itself.**

## Modules

| Module | Purpose |
|---|---|
| `commons` | Platform-agnostic core: annotation-driven command engine, scheduler, GUI builders, economy/database service contracts, Discord webhooks, i18n, math/text helpers. No Minecraft classes. |
| `core` | Minecraft-facing utilities shared by both loaders: Brigadier command bridge, `ItemBuilder`, boss bars, scoreboards, particles/sounds, loot. |
| `fabric` | Fabric platform bootstrap (`LuxFabricInitializer`) — wires `commons`/`core` providers to Fabric implementations. |
| `neoforge` | NeoForge platform bootstrap (`LuxNeoForgeInitializer`) — same job as `fabric`, for NeoForge. |
| `cobblemon` | The main event — Cobblemon-specific hooks: world bosses, dialogue/NPCs, battle scripting, PC/party storage, dynamic spawning, economy hooks, cinematic FX. Entry point: `LuxCobblemon`. |
| `database` | Optional async database layer (`LuxDatabase`) with saved player and shared data (`Attributes`, `PersistentAttribute`), used by `cobblemon` at runtime if present. |
| `economy` | Standalone Bukkit-side plugin (`LuxEconomy`, ships as `LuxEcoCore`) exposing the `LuxEconomyCore` contract for a bridge plugin to connect Vault to a Cobblemon-adjacent currency source. Deliberately has no `commons`/`core`/Cobblemon coupling. |
| `bukkit` | Bukkit/Spigot platform layer (`LuxBukkitBridge`) — player/GUI/event/scheduler wrappers plus the annotation-driven command engine, mirroring what `fabric`/`neoforge` provide. A library module (no `plugin.yml` of its own), meant to be shaded into a consumer plugin. |

Everything is optional except `commons` — pick only the modules your mod actually needs.

## What's in the box

The `cobblemon` module is where most of the API surface lives:

- **World Boss Framework** — custom wild Pokémon builder, boss bar/scoreboard sync, aggro/DPS tracking, phase and minion management, event hooks for loot/quests.
- **Dialogue & NPCs** — fluent multi-page dialogue trees (text/choice/input pages, custom speakers, dynamic per-render text), NPC battle animations and initiation helpers.
- **Battle Scripting** — force wild/player/NPC battles, species/level battle rules, health-threshold interceptors for cutscenes.
- **Safe Storage & Transactions** — PC box moves and Party↔PC transfers that go through Cobblemon's real sync path (no client desync), plus a validated IV/EV/nature/held-item property editor.
- **Dynamic Spawning** — timed swarm/outbreak events, region-scoped spawn rate & species control (`AreaSpawnManager`), and a hook into Cobblemon's natural spawn event (`SpawnInterceptor`).
- **Economy Hooks** — pluggable Pokémon appraisal/pricing chain.
- **Cinematic & FX** — Snowstorm particle effects, move particles, sounds, pre-built animation triggers.

The `commons`/`core` modules give you the cross-platform foundation everything else is built on: a Brigadier command wrapper, tick-based scheduler, chest GUI + pagination builders, player abstraction, attribute/metadata storage, Discord webhooks, i18n, and math/cooldown utilities.

Not everything on the roadmap is finished — see [`TODO.md`](TODO.md) for the full phase-by-phase status. No known critical gaps are currently open; the prior GTS listing/purchase dupe risk and the Fabric/NeoForge permission-bypass bug have both been fixed (see `TODO.md`'s CRITICAL section for the incident writeups).

## Requirements

- Java 21
- Minecraft 1.21.1
- Fabric Loader or NeoForge, depending on your target platform
- Kotlin 2.1.10 (pulled in automatically via the Gradle plugin)

## Adding LuxAPI to your project

LuxAPI is a **compile-time library, not a separately-installed mod**. Players don't download a `LuxAPI.jar` and drop it in `/mods` next to your mod — you pull LuxAPI in at build time and bundle the modules you use directly into your own mod's final jar, the same way you'd bundle any other library.

### Step 1 — make sure Maven Central is in your repositories

LuxAPI publishes to Maven Central under group `io.github.nova-co`, matching the version in this repo's root `build.gradle.kts` (currently `1.10.1`). Most Gradle projects already have `mavenCentral()` in their repositories by default — nothing extra to add.

If you want to build against an unreleased local change instead (e.g. you're testing a fix against this repo before it's published), run `./gradlew publishToMavenLocal` here and add `mavenLocal()` to your project's repositories — it takes priority over Central automatically.

### Step 2 — depend on the modules you need

Two of the published artifacts (`core` and `cobblemon`) carry an **`official` classifier** — pre-remap classes built against Mojang's official mappings — so they can be consumed as plain libraries with no Loom remap step required. `commons` has no Minecraft classes, so it needs no classifier. Pick only the modules your mod actually needs:

```groovy
// A platform-agnostic module (e.g. your "common" sourceset in a multi-loader setup)
dependencies {
    implementation "io.github.nova-co:commons:1.10.1"
    implementation "io.github.nova-co:core:1.10.1:official"
    implementation "io.github.nova-co:cobblemon:1.10.1:official"
}
```

### Step 3 — wire up the platform module, and bundle everything

Each loader-specific module (`fabric` or `neoforge`) needs its bootstrap class present at runtime, plus the modules from Step 2. Pull the bootstrap module with its transitive `core`/`cobblemon`/`commons` dependencies excluded (you're already depending on those directly, so this avoids pulling them twice), then bundle all of it into your shipped jar with a shading plugin (e.g. `com.gradleup.shadow`):

```groovy
dependencies {
    // Platform bootstrap — exclude what you already declared above
    modImplementation("io.github.nova-co:fabric:1.10.1") {
        exclude group: "io.github.nova-co", module: "core"
        exclude group: "io.github.nova-co", module: "cobblemon"
        exclude group: "io.github.nova-co", module: "commons"
    }

    // Bundle every LuxAPI module your mod uses into the final jar
    shadowBundle "io.github.nova-co:fabric:1.10.1"
    shadowBundle "io.github.nova-co:cobblemon:1.10.1:official"
    shadowBundle "io.github.nova-co:core:1.10.1:official"
    shadowBundle "io.github.nova-co:commons:1.10.1"
}
```

(`shadowBundle` here is whatever configuration your shading plugin feeds into its shadow-jar task — see the Shadow plugin's own docs for the exact setup.) The NeoForge module follows the identical shape, swapping `fabric` for `neoforge`.

This repo's own `fabric.mod.json`/`neoforge.mods.toml` and the `:fabric:runClient`/`:neoforge:runClient` tasks exist so LuxAPI can be booted standalone *for developing and testing LuxAPI itself* — they aren't a template for how your mod should depend on it.

## Core concept: `LuxPlayer`

Almost every API surface in LuxAPI takes a `LuxPlayer`, not a raw `ServerPlayer` — it's the cross-platform player abstraction that lets the same call work identically on Fabric, NeoForge and Bukkit. You get one from `PlayerManager`:

```kotlin
val luxPlayer: LuxPlayer? = PlayerManager.getPlayer(uuid) // or getPlayer(name)
```

Command handlers and GUI callbacks hand you a `LuxPlayer` directly. If you need the underlying platform player back for a Minecraft-native API, `LuxPlayer.parent` holds it (cast to `ServerPlayer`, or to `Player` on Bukkit). Read `parent` again when you need it instead of keeping it: Minecraft creates a new `ServerPlayer` on respawn. The `LuxPlayer` itself can be kept while the player is online.

The everyday actions need no platform code:

```kotlin
fun startRound(player: LuxPlayer) {
    val saved = player.saveInventory()          // main slots, armour and offhand; saved.data is plain text
    player.setMetadata("inventory", saved)

    player.teleport(Location("minecraft:overworld", 0.5, 80.0, 0.5, yaw = 90f))
    player.sendTitle("Ready", "Go!", fadeIn = 5, stay = 40, fadeOut = 5)
    player.sendActionBar("Round 1")
    player.playSound("minecraft:entity.player.levelup", pitch = 1.5f)
}

fun endRound(player: LuxPlayer) {
    player.getMeta<InventorySnapshot>("inventory")?.let(player::restoreInventory)
    player.runCommand("spawn")                  // as the player, with the player's own permissions
}
```

- `teleport` returns false for an unknown world or a cancelled teleport. Use `player.teleport(other)` to go to another player.
- `restoreInventory` replaces the whole inventory. A damaged snapshot throws `IllegalArgumentException` and changes nothing. A snapshot from Fabric or NeoForge cannot be restored on Bukkit, nor the other way round.
- `freeSlots` is the number of empty main inventory slots. Check it before giving items: `if (player.freeSlots == 0) player.sendMessage("&cYour inventory is full.")`.
- Metadata is gone when the player leaves. To keep a snapshot for longer, store `saved.data` with `Attributes`.
- Messages, titles and sounds work from any thread. Everything else must run on the main thread.

### Colors

Messages, titles, action bars, kick reasons and all GUI texts understand `&` codes and hex colors. Nothing has to be converted first:

```kotlin
player.sendMessage("&aBought &lone &#FF8800Fire Stone")
```

An `&` that does not start a code is kept, so "Fish & Chips" is safe. In a text such as "R&D" the `&D` is a code: write "R & D" instead. Call `text.stripColors()` on text typed by players to keep them from adding colors.

## Quick start

LuxAPI starts by itself on Fabric and NeoForge, and with one call on Bukkit. See [`fabric`](#fabric), [`neoforge`](#neoforge) and [`bukkit`](#bukkit) for what your mod has to provide. Put your own setup in an `InitializationTask`, which runs as soon as LuxAPI is ready:

```kotlin
class MyModInit : InitializationTask {
    override fun run() {
        LuxFabricInitializer.commandManager.register(ShopCommand()) // or LuxNeoForgeInitializer
    }
}
```

For manual in-game testing during development, both platform modules have run tasks:

```bash
./gradlew :fabric:runClient      # or :fabric:runServer
./gradlew :neoforge:runClient    # or :neoforge:runServer
```

From there, the scheduler is a good first thing to reach for:

```kotlin
LuxAPI.getScheduler().runLater(20L) {
    println("Runs 1 second later")
}
```

## Usage by module

A minimal, working example for each module. All snippets assume LuxAPI has started.

### `commons`

The tick-based scheduler is available everywhere through `LuxAPI`:

```kotlin
LuxAPI.getScheduler().runRepeating(0L, 20L) {
    println("Runs every second")
}
```

#### Commands

The same class works on Fabric, NeoForge and Bukkit:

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
    fun reload(sender: CommandSender) { /* slow work off the main thread */ }
}

// Fabric: LuxFabricInitializer.commandManager, NeoForge: LuxNeoForgeInitializer.commandManager,
// Bukkit: BukkitCommandManager(plugin)
commandManager.register(ShopCommand())
```

- **Sender:** the first parameter. Use `LuxPlayer` for commands only players can run, `CommandSender` to allow the console too.
- **Arguments:** `Int`, `Long`, `Double`, `Float`, `Boolean`, `String`, enums, `LuxPlayer`, `OfflinePlayer` and the platform's own player type. Add your own type with `InjectorRegistry.register`. Without `@Arg` an argument is required.
- **Typing:** `"two words"` counts as one argument and `@s` means the sender. Wrong, missing or extra arguments show the usage line.
- **Suggestions:** `@TabComplete(OtherPlayers::class)` on an argument suggests everyone online except the sender. For your own list, implement `TabHandler`.
- **Nested names:** put spaces in the name (`"stats reload"`). The longest matching name wins, and `""` is the method that runs when no sub-command is typed.
- **Permissions:** a sender does not see commands, sub-commands or suggestions they may not use.
- **`@Async`:** arguments are read on the main thread and the method runs off it. Go back with `LuxAPI.getScheduler().run { }` before touching players or worlds.

Split a large command over several classes by putting `@SubCommand` on the class. Its name and permission apply to everything inside:

```kotlin
@SubCommand("npc", permission = "mymod.shop.npc")
class NpcCommands {
    @SubCommand("edit")
    fun edit(sender: CommandSender, @Arg("name") name: String) { /* /shop npc edit <name> */ }
}

commandManager.register(ShopCommand(), NpcCommands())
```

To translate the built-in messages, add `luxapi.command.*` keys to your language files, e.g. `luxapi.command.usage` with the placeholder `{usage}`. The keys are listed in `CommandMessages`.

#### GUIs

The same code opens a chest GUI on Fabric, NeoForge and Bukkit:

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

- **Slots** count from 0, left to right and top to bottom. A `pane` has its own coordinates, starting at its top-left corner, and can hold more panes. A pane with `pages` cannot overlap another one with `pages`.
- **Pages** belong to each viewer, and the next/previous buttons work by themselves. The list passed to `pages` is read again on every page change and `refresh(player)`, so change the list and refresh to update the screen.
- **Moving between GUIs** keeps the player's cursor where it is, whatever the size of either GUI. Call `open` on the next one directly; don't close the current one first.
- **`onClose`** runs once per viewer, whether they closed the GUI, moved to another screen or disconnected. You may open another GUI from it; it appears on the next tick.
- **Items stay in the GUI** unless a click handler sets `event.isCancelled = false`.

Every item can be protected against repeated or slow clicks:

| Call | Effect |
|---|---|
| `.cooldown(1000)` | Ignores more clicks from the same player for 1000 ms. |
| `.singleClick()` | Runs once per player until they open the GUI again. |
| `.async()` | Runs the handler off the main thread. Go back with `LuxAPI.getScheduler().run { }` before touching the GUI, player or world. |

`GuiScreens` has ready-made screens, each opened for one player: `confirm`, `selectOne`, `selectMany`, `number` and `toggle`. Leaving a question unanswered counts as cancelling.

```kotlin
GuiScreens.confirm(player, "Sell this Pokémon?", onCancel = { menu.open(it) }) { sell(it) }

GuiScreens.number(player, "How many?", initial = 1, range = 1..64) { buyer, amount -> buy(buyer, amount) }

GuiScreens.selectOne(player, "Choose a warp", warps, { item("ender_pearl", it.name) }) { traveller, warp ->
    warp.teleport(traveller)
}
```

Pass a `ScreenButtons` to translate or restyle their buttons. `LuxAPI.createMenu()` and `LuxAPI.createPaginatedMenu()` still return the plain builders if you prefer chained calls.

#### Permissions

Command permissions are checked through one platform-independent entry point, `LuxPermissions`, which works for players, console and command blocks alike. Each platform registers a `PermissionChecker` at startup, so you never branch on platform:

```kotlin
if (LuxPermissions.has(sender, "mymod.heal.others")) {
    // ...
}
```

Resolution order: the installed permission provider (e.g. LuckPerms) is asked first and may grant or deny any node, including to operators. If no provider has an opinion, a vanilla op-level floor applies: level 4 for players, level 2 for console and command blocks. A blank node or a failing checker is always denied.

| Platform | Backend | Notes |
|---|---|---|
| Fabric | `fabric-permissions-api` (bundled in the Fabric jar) | Provider rules apply to players, console and command blocks. |
| NeoForge | NeoForge `PermissionAPI` | Nodes must exist before the server starts; see below. Console and command blocks use the op-level 2 floor because NeoForge has no non-player lookup. |
| Bukkit | The server's native `hasPermission` | Honours any installed permission plugin. |

On NeoForge, permission nodes can only be added while the server initializes its permission handler. LuxAPI collects every `permission` you put on `@Command` and `@SubCommand` as the command is registered, so register commands during mod startup. A node used at runtime that was never declared (or was declared too late) falls back to the op-level floor and logs one warning.

To plug in your own backend, implement `PermissionChecker` and register it before your commands are created:

```kotlin
class MyChecker : PermissionChecker {
    override fun has(sender: CommandSender, node: String): Boolean = /* your lookup */ false
    override fun declare(node: String) { /* optional: pre-register the node */ }
}

ServiceManager.register(PermissionChecker::class.java, MyChecker())
```

### `core`

Build a Minecraft `ItemStack` (1.21+ Data Components) and register a Brigadier-backed command without touching the vanilla dispatcher directly:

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

### `fabric`

`LuxFabricInitializer` wires everything up automatically on `onInitialize()` — you don't call it yourself. To hook your own setup logic into that startup sequence without editing LuxAPI, implement `InitializationTask` and declare it under the `luxapi:init` entrypoint in your own `fabric.mod.json`:

```kotlin
class MyModInit : InitializationTask {
    override fun run() {
        println("MyMod is ready — LuxAPI has finished initializing.")
    }
}
```

```json
{
  "entrypoints": {
    "main": ["com.novaco.luxapi.fabric.LuxFabricInitializer"],
    "luxapi:init": ["com.example.mymod.MyModInit"]
  }
}
```

The `main` line is needed when you bundle LuxAPI into your jar, because Fabric then reads your `fabric.mod.json` and not the one from LuxAPI. Several mods may list it.

### `neoforge`

Same idea as Fabric — `LuxNeoForgeInitializer` runs automatically. `NeoForgeInitScanner` discovers `InitializationTask` implementations across loaded mods without any manifest entry needed on NeoForge; just make sure your class has a no-arg constructor and implements the interface:

```kotlin
class MyModInit : InitializationTask {
    override fun run() {
        println("MyMod is ready on NeoForge — LuxAPI has finished initializing.")
    }
}
```

LuxAPI starts right after the constructor of your mod. If you need the scheduler, GUIs or commands inside the constructor, make `LuxNeoForgeInitializer(modEventBus)` its first line. Starting LuxAPI twice does nothing.

### `cobblemon`

On Fabric and NeoForge this module starts with LuxAPI when Cobblemon is installed. Without Cobblemon the rest of LuxAPI still works, so a mod can treat Cobblemon as optional as long as it does not use this module's classes then.

Editing a caught Pokémon's properties safely (validated, packet-synced, no manual sync code needed):

```kotlin
PokemonPropertyManager.setIV(pokemon, Stats.SPEED, 31)
pokemon.setNature("adamant")
```

Moving Pokémon between a player's party and PC through Cobblemon's real sync path:

```kotlin
luxPlayer.depositPokemonToPC(partySlot = 1)
luxPlayer.withdrawPokemonFromPC(box = 0, slot = 0, toPartySlot = 1)

val shinies = luxPlayer.getShinyPokemonInPC()
```

Restricting spawns in a region — say, a safe zone with no wild Pokémon:

```kotlin
AreaSpawnManager.registerArea(
    SpawnArea(
        dimension = Level.OVERWORLD,
        region = Cuboid(Vector3D(0.0, 64.0, 0.0), Vector3D(50.0, 80.0, 50.0)),
        weightMultiplier = 0.0F
    )
)
```

Hooking natural spawns:

```kotlin
SpawnInterceptor.onPokemonSpawn { event ->
    if (event.species == "Mewtwo") event.cancel()
}
```

Changing or cancelling what Cobblemon is about to do:

```kotlin
PokeballManager.onCatchRate { event -> event.catchRate *= 1.5F }

PokemonInterceptor.onRelease { event ->
    if (event.pokemon.shiny) event.cancel()
}
```

Every hook returns its subscription, so call `unsubscribe()` on it to stop listening.

| Hook | The listener can |
|---|---|
| `BattleInterceptor.onBattleEnded` | read the result |
| `PokeballManager.onCatchRate` | change the catch rate |
| `PokemonInterceptor.onShinyChance` | change the shiny rate ("1 in N", lower is shinier) |
| `PokemonInterceptor.onExperienceGain` | change the amount or cancel |
| `PokemonInterceptor.onEvGain` | change the amount or cancel |
| `PokemonInterceptor.onRelease` | cancel |
| `PokemonInterceptor.onSendOut` | cancel |
| `PokemonInterceptor.onHeldItemChange` | change the items or cancel |

NPC `onBattleEnd` callbacks receive `VICTORY`, `DEFEAT`, `FLED` (the player forfeited) or `DRAW` (the battle was stopped, for example by a disconnect). They run on the server thread one tick after the battle closes.

Do not cancel `onSendOut` for a switch during a battle: Cobblemon waits for the send out, so the battle hangs until it is stopped.

### `database`

Save plain Kotlin classes without writing SQL. SQLite is the default and needs no setup:

```kotlin
// once, during startup:
LuxDatabase.init(DatabaseConfig(), dataFolder)

data class Wallet(var coins: Long = 0, var gems: Int = 0)

val wallets = Attributes.player("mymod:wallet") { Wallet() }
    .onLoad { player, wallet -> player.sendMessage("You have ${wallet.coins} coins") }

// online players (null while the data is still loading):
wallets[player]?.let { it.coins += 50 }

// anyone, online or offline; saved right away, and undone if the block throws:
wallets.edit(uuid) { coins += 100 }
wallets.read(uuid).thenAccept { println(it.coins) }
```

Data shared by several players, loaded while at least one of them is online:

```kotlin
val guilds = Attributes.shared("mymod:guild", { player -> guildIdOf(player) }) { Guild() }

guilds[player]?.let { it.bank += 10 }
guilds.refresh(player) // after the player changed guild
```

- Values are saved when the player leaves, every 5 minutes if they changed (`Attributes.autoSaveTicks`), and when the server stops.
- Read and change values on the main thread. `onLoad`, `edit` and `read` already run there.
- If loading fails, the error is logged, the value stays `null`, and the stored data is not overwritten.
- Fields you add later start with their default. Use simple fields: numbers, text, `UUID`, lists, maps and other plain classes.
- On Bukkit, call `LuxDatabase.shutdown()` from `onDisable()`. If you create the `DatabaseService` yourself, keep it open until the server has stopped.

When data must be queried by column, e.g. for a ranking, write the SQL yourself with a `PersistentAttribute`. Create its table with `registerMigrations`:

```kotlin
class PlayerWallet(uuid: UUID) : PersistentAttribute(uuid) {
    var coins: Long = 0

    override fun loadData(service: DatabaseService) {
        coins = service.query("SELECT coins FROM wallets WHERE uuid = ?").bind(uuid)
            .map { it.getLong("coins") }.executeOne() ?: 0
    }

    override fun saveData(service: DatabaseService) {
        service.update("REPLACE INTO wallets (uuid, coins) VALUES (?, ?)").bind(uuid, coins).execute()
    }

    override fun onLoaded() {
        // runs on the main thread
    }
}

AttributeManager.registerAttribute(PlayerWallet::class.java)

val wallet = luxPlayer.getAttribute<PlayerWallet>()
```

To store other text by key, use the `DataStore` service from `commons`; `LuxDatabase.init` registers an SQL implementation, and you can register your own.

#### Choosing a database

Load the settings from `database.yml` instead of using the defaults, and server owners can pick the database with `type`:

```kotlin
LuxDatabase.init(ConfigService.load(DatabaseConfig::class.java, dataFolder), dataFolder)
```

| `type` | Data is kept in | Add to your mod |
|---|---|---|
| `SQLITE` (default) | a local file | nothing |
| `H2` | a local file | `com.h2database:h2:2.6.260` |
| `MYSQL`, `MARIADB` | a server | nothing |

H2 and MySQL cannot undo a `CREATE TABLE` when a migration fails, so put each one in its own `Migration`.

`MYSQL` encrypts the connection when the server supports it, but does not check the certificate. MySQL 8 users with the default login (`caching_sha2_password`) need this, so leave TLS on in the server. A server that only offers TLS 1.0 or 1.1 cannot be used: turn on TLS 1.2, or turn TLS off. `MARIADB` does not encrypt.

To support another database, describe it once and register it before `init`:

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

#### Redis

Keep `Attributes` in Redis instead. Code that uses `Attributes` stays the same. Add `redis.clients:jedis:8.1.0` to your mod, without its Gson and SLF4J, which Minecraft already has:

```kotlin
LuxDatabase.useRedis(ConfigService.load(RedisConfig::class.java, dataFolder)) // settings in redis.yml
```

- `PersistentAttribute` and migrations still need SQL. Call `LuxDatabase.init(...)` as well, before or after `useRedis`.
- Redis keeps data in memory. Turn on its append-only file and use the `noeviction` policy, or data can be lost when Redis restarts or runs out of memory.
- Do not let a player be on two servers that share data at the same moment: the server that saves last wins.

### `economy`

`economy` ships as its own Bukkit plugin (`LuxEcoCore`). A bridge plugin implements `LuxEconomyCore` against its real economy backend (e.g. Vault) and registers it once:

```kotlin
LuxEconomyManager.registerProvider(object : LuxEconomyCore {
    override fun getBalance(playerUuid: UUID): Double = vaultEconomy.getBalance(playerUuid)
    override fun deposit(playerUuid: UUID, amount: Double) = vaultEconomy.depositAsync(playerUuid, amount)
    override fun withdraw(playerUuid: UUID, amount: Double) = vaultEconomy.withdrawAsync(playerUuid, amount)
})

// anywhere else that needs it:
val balance = LuxEconomyManager.getProvider().getBalance(playerUuid)
```

### `bukkit`

One call from your plugin's `onEnable()` wires up the player/GUI/event/scheduler bridges:

```kotlin
class MyPlugin : JavaPlugin() {
    override fun onEnable() {
        val playerManager = LuxBukkitBridge.initialize(this, initPackage = "com.example.myplugin.init")
    }
}
```

Any `InitializationTask` under `com.example.myplugin.init` is auto-discovered in your plugin's jar and run — no manifest entry needed on Bukkit. PlaceholderAPI is optional: the `%lux_...%` placeholders are registered only when it is installed.

## Building & testing

```bash
./gradlew build
```

To run a single module's tests (the `cobblemon` module requires **JDK 21** specifically — point `JAVA_HOME` at a JDK 21 install if your default is older):

```bash
./gradlew :cobblemon:test
```

CI (`.github/workflows/build.yml`) runs `./gradlew build` on every push to `main` and every PR — still run tests locally before opening one, CI is a backstop, not a substitute.

## Project status

LuxAPI is under active development. Phases 1–12 of the roadmap are complete. Phase 13 (module fixes & process cleanup) is in progress; Phases 14 (test coverage) and 15 (distribution) are open. See [`TODO.md`](TODO.md) for the authoritative, up-to-date breakdown — it's kept current after every session, including honest notes on scope corrections and known limitations.

## Contributing

No formal contribution process yet. If you're interested in contributing, open an issue or PR and we'll figure it out from there.

## License

MIT — see [`LICENSE`](LICENSE).
