<div align="center">

# LuxAPI

A Kotlin API for writing [Cobblemon](https://cobblemon.com/) mods and sidemods.

Players, commands, GUIs and data work the same way on Fabric, NeoForge and Bukkit.

[![Build](https://github.com/Nova-Co/LuxAPI/actions/workflows/build.yml/badge.svg)](https://github.com/Nova-Co/LuxAPI/actions/workflows/build.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.nova-co/commons?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.nova-co/commons)
[![Codacy Badge](https://app.codacy.com/project/badge/Grade/4b03f29fdb4f4e278523332a0861fef8)](https://app.codacy.com/gh/Nova-Co/LuxAPI/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_grade)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

![Java 21](https://img.shields.io/badge/Java-21-orange)
![Kotlin 2.1.10](https://img.shields.io/badge/Kotlin-2.1.10-blueviolet)

[Features](#features) · [Modules](#modules) · [Installation](#installation) · [Quick start](#quick-start) · [Guides](#guides) · [API reference](https://nova-co.github.io/LuxAPI/) · [Changelog](CHANGELOG.md)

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
| GUIs | Chest menus with panes, pages, in-place updates, player inventory clicks, idle open, and ready-made confirm, select, number, toggle and text input screens |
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

![Fabric 1.21.1](https://img.shields.io/badge/Fabric-1.21.1-dbcaab?style=for-the-badge&logo=curseforge&logoColor=black)
![NeoForge 1.21.1](https://img.shields.io/badge/NeoForge-1.21.1-e08328?style=for-the-badge&logo=curseforge&logoColor=white)
![Bukkit 1.21.1](https://img.shields.io/badge/Bukkit-1.21.1-4CAF50?style=for-the-badge)
![Cobblemon 1.8.4](https://img.shields.io/badge/Cobblemon-1.8.4-cb303c?style=for-the-badge&logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABQAAAAUCAYAAACNiR0NAAAFMUlEQVR42l2Ua0xTdxjGn%2F85p6elhQIiNykXUbHCLlEUWBiXKCJbHHM6mRjn0Ew347LNmZksLiHu25LNaLbEbM44PygRkiVuS3RTE%2BuVGBiUW4GWS0ul9EJP7z29nP%2FZh6EzPl%2FevG%2BePO%2BXJz8WL6izs5NpbGwkBsNdeelUCCANQPAFK3k2CXm2kRfiGOAUfWrU5aw681pd%2FUGP25OcmZq87Be8f7Asr48nIq6AKHQRQgAQyDIFgLLCrMIQ%2B%2F%2B3SgXQJelyS09UlK8%2FSyhzdM8HHa3vdbzPp2qzVRMmc9XadWX7Pv7ieIuC0%2BwKCL6EP%2Bi9B8gpK3X683V1LRf8gcBGDgAa0MAaiCGhyyn9cvvOXd9ue6sV506fxZp1FdTjdJOJsUlwnEJu3t6KwpIiiVOmMiyr%2BKZmU9N%2BQqDc0fZuyYLDiweG230sAGKFlQJsU1Hh6h8Of36M9wt%2BacI0hRHjEJORuYL4BS8JB7ykqLSc3Lx%2Bm50aH2H2HtjPNDS1LKeyKkPBq6Ubv%2Fc4Z%2B2mfRwAeXla%2Fmc79rSfcTxZkC799DPhVcu4cDgKq8WIWNCHxaAfwYCAXsMtWCyTqK6twfpN1XI0EpBdLldydMjIB4TFXwC4OQDZpWvXdW5rfZtKySS5cvEKGe6%2FByolIUlJ%2FGMeRYmCRybD4l7%2FfWgkCQtz85izPiGJeIwU6HIZFU9hNUsOAIQDoCkoLNZotRrG2G%2BU8wpKYLdOwrVgB8sr8aE2Eye0yyBTCd%2BF%2FbgiRjA0OgC2W43s%2FALwvASP2w2OV2gAyAyAyLzdNtd7vx%2B9D42yeXwMIZ8XgXgCx%2FlMnM7SIez3QUow%2BD6rBL9qs5EDwGqzQAz7ZH15ORMMhBAI%2BYYAgAUQjociK22z1hpRFCXBM8f4BA869h8Cl5MHw8gIBja8DIM2DV53AHXqdCxG%2FRggMqgowuX0MGI0jHHzwNcA%2FFwKn9ba2Lz9aEPzVnrt6lXOMeeFDIKmxibkFZfgVNiLNza%2FiWGLGTcifVDOmMEreIihALw0IbE8y82axy8CDfMNAMcoWXVRZU0Vp6%2FQyzX1W5GWng2AIhgOQsOy0BIGNvMkRI8btkUnfPEYUgkDChlKVQpRKtVISPQhYEiGECJMksaTToeThEOibJmcBiAjmUjA5xWQl5%2BLjgMfgVNxSFOrUfzqBlzLzMDjhAiaSGJZ1nI5b4VOlpIxHQCgEmA5ibG73a6qYCC2cmJ0kMbECFGlqNHbex8My6OxfjNer20ApRQZ2kyYBQ%2FuzliQwrF4ZWM1Zi1TjOB1ng%2BLoWGHw8GwCSRCFPHfHFbb3votm9Prt7TIXm%2BEuF12%2FP3XnxifHMeaNWUwjZvQdfUSJsaMSEvRoLRML%2BsrKjA3OxM0mQe%2FAuAHAK67u5tta2sLvFS7aWFne3uxy%2BmJKVUapUKhQn5BIQx3b6G%2FvxdUpojFYlCp1MjNz8Peg4fphR%2FPsWPG3mMAbEuNkVhXj4u1wopoJBm2TluaE3FZbbdO0KraOmRllyIWE6FJTSElq%2FTwCwIOHDlCxTiR7ty8zilVisWJ6eGTAHxL1JLZ%2F8AAhKP%2BYYvF1DXc1xdYoStsPPTpJ8TxxEWmLVNkZ%2Fs7dPXaSmqz2qFNz2BiMcIMDzx6NDTW20wImV3iqvy02E%2FFEEKEuCTeoXEadc7PV%2FsEtzg5NpjkWFYpRqPMnHWWjA0%2BfiB4HaZ4PHLSHxRGljLoixh%2FFrobu0kPeiQAOgBMcW4xEwzG6jklq%2BIVbNjusl1%2B3v98GAD8C%2BifgT9SlCcDAAAAAElFTkSuQmCC)

**Repository:** `mavenCentral()` · **Group:** `io.github.nova-co` · **Version:** `1.11.0`

### Fabric & NeoForge (Jar-in-Jar)

Nest LuxAPI with Loom's `include` — **do not shade/unpack** (two shaded mods will fail to boot on NeoForge). See [`examples/daily-reward`](examples/daily-reward) for a complete working setup.

```groovy
def luxVersion = '1.11.0'
def luxLibraries = [
        'org.spongepowered:configurate-yaml:4.1.2',
        'org.spongepowered:configurate-core:4.1.2',
        'org.yaml:snakeyaml:1.28',
        'io.leangen.geantyref:geantyref:1.3.15',
        'com.zaxxer:HikariCP:5.1.0',           // optional: only with database
        'org.xerial:sqlite-jdbc:3.45.1.0'      // optional: only with database
]
```

<details open>
<summary><b>Fabric</b></summary>

```groovy
dependencies {
    modImplementation("io.github.nova-co:fabric:$luxVersion") { transitive = false }
    implementation("io.github.nova-co:core:$luxVersion:official") { transitive = false }
    implementation("io.github.nova-co:cobblemon:$luxVersion:official") { transitive = false }
    implementation("io.github.nova-co:commons:$luxVersion") { transitive = false }
    implementation("io.github.nova-co:database:$luxVersion") { transitive = false }

    include "io.github.nova-co:fabric:$luxVersion"
    include "io.github.nova-co:core:$luxVersion"
    include "io.github.nova-co:cobblemon:$luxVersion"
    include "io.github.nova-co:commons:$luxVersion"
    include "io.github.nova-co:database:$luxVersion"

    luxLibraries.each { implementation it; include it }
}
```

</details>

<details>
<summary><b>NeoForge</b></summary>

```groovy
dependencies {
    modImplementation("io.github.nova-co:neoforge:$luxVersion") { transitive = false }
    implementation("io.github.nova-co:core:$luxVersion:official") { transitive = false }
    implementation("io.github.nova-co:cobblemon:$luxVersion:official") { transitive = false }
    implementation("io.github.nova-co:commons:$luxVersion") { transitive = false }
    implementation("io.github.nova-co:database:$luxVersion") { transitive = false }

    include "io.github.nova-co:neoforge:$luxVersion"
    include "io.github.nova-co:core:$luxVersion:official"
    include "io.github.nova-co:cobblemon:$luxVersion:official"
    include "io.github.nova-co:commons:$luxVersion"
    include "io.github.nova-co:database:$luxVersion"

    luxLibraries.each { implementation it; include it }
}
```

> Client requires NeoForge 21.1.197+. Test with the built jar in a server's `mods/` folder (`runServer`/`runClient` do not load nested LuxAPI on NeoForge).

</details>

### Bukkit / Spigot / Paper

```groovy
dependencies {
    compileOnly "io.github.nova-co:commons:1.11.0"
    compileOnly "io.github.nova-co:bukkit:1.11.0"
}
```

Load at runtime via `plugin.yml` `libraries:` (recommended), or shade and relocate `com.novaco.luxapi`.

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
| [GUIs](guides/guis.md) | Menus, panes, pages, in-place updates, and ready-made confirm, select, number and text input screens |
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

## Contributing

There's no formal process yet. If you have an idea, open an issue. See [`CHANGELOG.md`](CHANGELOG.md) for release history and [`TODO.md`](TODO.md) for the roadmap.

## License

[MIT](LICENSE) © 2026 Nova Co.

LuxAPI is an independent project and is not affiliated with Cobblemon, Mojang or Microsoft.
