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

[Features](#features) · [Modules](#modules) · [Installation](#installation) · [Quick start](#quick-start) · [Guides](#guides) · [API reference](https://nova-co.github.io/LuxAPI/) · [Status](#project-status)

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

**Requirements:** Java 21 and Minecraft 1.21.1. The `cobblemon` module targets Cobblemon 1.8.4. Its NeoForge client does not start on NeoForge 21.1.192 or older, because those versions bundle MixinExtras 0.4.1. Use 21.1.197 or newer on the client.

LuxAPI is on Maven Central under `io.github.nova-co`. This page and the guides describe `1.11.0`, which is not released yet. Until it is, use one of these:

- **Released version:** depend on `1.10.0`. Some features described here are not in it.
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

| Guide | What it covers |
|---|---|
| [Players](guides/players.md) | `LuxPlayer`, inventory snapshots, titles, join, leave and chat events |
| [Commands and permissions](guides/commands.md) | Command classes, sub-commands, arguments, suggestions, permission backends |
| [GUIs](guides/guis.md) | Menus, panes, pages, and ready-made confirm, select and number screens |
| [Config files](guides/config.md) | YAML files as classes, rules for values, migrations, conditions such as `level > 50` |
| [Database](guides/database.md) | Saved player data, your own SQL, choosing a database, Redis |
| [Cobblemon](guides/cobblemon.md) | Party and PC, spawning, events, bosses, battles, prices, trades, control hooks |
| [Helpers](guides/helpers.md) | Scheduler, `ItemBuilder`, Brigadier |
| [Discord](guides/discord.md) | Slash command bot |
| [Economy](guides/economy.md) | `LuxEcoCore` and bridges to another economy, for Bukkit |
| [Testing your mod](guides/testing.md) | Unit tests with a fake server, without Minecraft |

- [API reference](https://nova-co.github.io/LuxAPI/): every public class, except in `economy`. It follows `main`, so it can be ahead of the latest release.
- [`examples/daily-reward`](examples/daily-reward): a complete mod for both loaders, and a start for your own.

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
| API reference, example mod | Done |
| Starter template | Planned, after the 1.11.0 release |

[`TODO.md`](TODO.md) has the full roadmap and known gaps. [`CHANGELOG.md`](CHANGELOG.md) lists changes.

## Contributing

There's no formal process yet. If you have an idea, open an issue.

## License

[MIT](LICENSE) © 2026 Nova Co.

LuxAPI is an independent project and is not affiliated with Cobblemon, Mojang or Microsoft.
