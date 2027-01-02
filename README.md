<div align="center">

# LuxAPI

**A Kotlin Developer API for [Cobblemon](https://cobblemon.com/) sidemods and cross-platform Minecraft servers.**

Build commands, GUIs, world bosses, dialogues, persistence, and unit tests once — run on **Fabric**, **NeoForge**, and **Bukkit** without platform boilerplate or Mixins.

[![Build](https://github.com/Nova-Co/LuxAPI/actions/workflows/build.yml/badge.svg)](https://github.com/Nova-Co/LuxAPI/actions/workflows/build.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.nova-co/commons?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.nova-co/commons)
[![Codacy Badge](https://app.codacy.com/project/badge/Grade/4b03f29fdb4f4e278523332a0861fef8)](https://app.codacy.com/gh/Nova-Co/LuxAPI/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_grade)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

![Java 21](https://img.shields.io/badge/Java-21-orange)
![Kotlin 2.1.10](https://img.shields.io/badge/Kotlin-2.1.10-blueviolet)

[Features](#features) · [Modules](#modules) · [Installation](#installation) · [Quick start](#quick-start) · [Guides](#guides) · [API reference](https://nova-co.github.io/LuxAPI/) · [Changelog](CHANGELOG.md)

<img src=".github/assets/luxapi-promo.webp" width="960" alt="Animation: a player types a LuxAPI raid command on a laptop, runs /raid in Minecraft, picks Charizard from the Raid Night menu, and the boss spawns in a burst of particles with a boss bar">

</div>

## Why LuxAPI?

- **Stop rewriting platform glue:** Commands, chest GUIs, player utilities, events, YAML configs, and database storage use one unified Kotlin API across Fabric, NeoForge, and Bukkit.
- **Ship Cobblemon features faster:** High-level builders for world bosses (phases, boss bars, damage rankings, minions), NPCs, dialogues, battle rules, swarms, and safe catch/shiny/exp/storage hooks.
- **Production-ready by default:** No Mixins, cursor-preserving in-place GUI updates, SQL-free data persistence (`Attributes` on SQLite/H2/MySQL/MariaDB/Redis), and a `testing` module to unit-test your mod without booting Minecraft.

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

One command class — runs unchanged on Fabric, NeoForge, and Bukkit.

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

![Fabric 1.21.1](https://img.shields.io/badge/Fabric-1.21.1-dbcaab?style=for-the-badge&logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABQAAAAUCAYAAACNiR0NAAAEYklEQVR42o2VWWxUVRjH%2F%2Bece%2B8snTu2My0IAyl0oTBTaKEC0gCVgJGogAYnkRhe9MWICUiCD9SkkvhEjKAJLomgxkRkaYiCgmExSAyk2AqEXhztMtN2bGdunentrHfucnwAEkBqOM8nv2%2FN7wMe8YXmV98INVQfBYCOjg4KgDzsH5sK0AHQiwBfvby5vqpSbt%2F68qZVtbWzfUOxkVlJTFwejgzrD4PSqYBKOEwAUDDUSw5p58rWFv%2FKJ1tqQgvqdk3jYtuqlvkz7iREHgkI9DIAtlkw05ls3hyOJ6w51bP5h%2B%2B%2FUzT00slEOrMTgBkOB8V7OVOWrCiqVR3w7W5cOG%2FHru2vBk6cOkcHYyOkoa6GhYL1kGV3YGAg1vrMldixi3v22HczfRBIAKCtranc75HXNYYa3lrasmjxhmfX8Bs3I1TTMigUdNK8aAEEgVXoeinUd%2FDjPq%2FDkRtVU6n%2FlBwOBkXOOZWd3hom0ZMbnlsb2vT8Ont0TKVv73gNK1csxkeffoWea7dIXe0c%2Fu7ubToD%2FRoC2%2FJgD0k4HGbHFKVUHfC3E2J37t%2FbXmpa2MD1Uolqk3kkxlNY1NiAzw%2B8h2%2BOfIcjnT%2BS8VRGSqc1i3NrW%2BvSYBfumRIPBAJuisIb659evWXN6uXzlzSHiCgyCn47omXZoJSizF0GdTyNYkFHNPY3oUwghBA5l8sH4qPje2gwGBQ3trbKXhdfMHP6tP1rn1rR%2FNKL661sNk9N0wJjFF6vG4ZhYWIii0Qyhc0vrEe5V7a%2FPX7SrK2Za1b6fZphGH8BAFNV1bJFa3uZW%2Fpi%2F952e%2BaMaVTTMiw9kYPDIUGSBNg2h8vlBAeHpmXhcjrt2Eic9vdHaVJNsmQi9UFWp1tVVS0JTaG5nzyxpGlFc1PIU%2BZ22iCEAgSPed3Q9RIKRR0EgCy7IYoCnE7J%2BuHMeRbpi14qWeaXuWJR0m3jV0WJZAFAYIy%2BXlXpRyg4j2uTOepyOSCKDG63E5OZHPSiAcMwIYoCJrQMH4zGrUuXr97qHxg5MjiUOPTAynHKOUE2m8HY6Jgd6Ysjky2AMQbTNOGV3ZA9LuTzeRSLhtn9ey%2FZd%2BCgVCH7NkaHkweCwaDU1tYm3NkWDgBsxnT%2Fz0bJkMf%2FSTXOnvW4ZZg2LRkWKso9IITAtmwQSq0T3%2F8kdF29fiWTLbzio%2B7%2B3mjUUFXVisVi9l0YALCxZComiswwzJKHUVpPCKGiKEEQGLjNoY6n8VtPL%2B%2Fqvn7h1h99h5U%2FhzqVWMy4F3KfvlpaIN64qSlNixtOd3Vde9NX4aW%2BinKe1vLUtjkikT77s0OHObi16ZoyeDochqQosKZyAO3uhgGA5vNpo9zvaezp6T139vwvgkMk5tHOUzh24gytqvIJFmeVd3pl%2FZ%2BI78qBDwwkzOFhVZM9jglCyWQ2k1vWHx1COq1FBYHuM1G8EI%2BnNEW5Pc2pgPfJsQ0QLgLmsoV1s3RuK26XCwA5e%2Fnqzc2Peir%2BBeSJ%2Fup4J%2B5vAAAAAElFTkSuQmCC)
![NeoForge 1.21.1](https://img.shields.io/badge/NeoForge-1.21.1-e08328?style=for-the-badge&logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABQAAAAUCAYAAACNiR0NAAAEcElEQVR42lWUS2xUZRiGn%2F8%2Ft7l07NB2eglWgUJbuSTItS0NCdcmNBpNWBEX7lybkMhCE12zRFcSky5ATYwbNdEoFgSsmYKmViopjdQW7HSGTjvTmTnnzDnn%2F10MBFh%2ByZcn3%2Fu9b17x8vYBvWfXdpKJGGEYAYAAtEYpjRBgGCbQmEEjhEQIAWi0BkNKqq7L79N%2FY%2B7bvZPXXxsh09aKNAykYaBVhJQGdjxOFIasl0oIIbBsGyElge%2BjVIQQEq01tm3xaKWINAzMI8MDHDh0AN%2FzsR2bRDKB5cRw19eZv3sHJxanp6%2BHMAxZmv8Ht1aju7efeDJJUK%2BjlEIrzYZMK0eGVzFrnofn%2BeSXlvF9j3RrC1EYcOfXG0x88zXprhc5894H%2BL7Pt2OfUV5eYu%2FJUfoODOHE49QqFcJ6gGlb1FwPUwpB7r8l0i1pgnoct1ph5reb5O%2F8yaHhYe4tPCRYWsAQAtuyGRgc4sHMFAD9B4eIJxPIJkFlvYKUAgnQlmkjDAJi8QRT41eYvXGVwUODDB4foV7M8%2BCTj1j8%2BEPqxTxDJ0YYHBrk7s1xbv%2F0PU4sRt33Ka%2BWABrA4kqRMAipBgFbwxKdtQLTc8u4syvs0SU60pqOtGaPLuHOrjA9t0xXtUC%2FrlHXYJomzS1pAEyAMAyxLBNUBGHIVickuTpJODXF3i11mjMOAJmCT3lqjB1enaoTIqIIgSaKIqrrladAIQQCjXaSxFIxWppcWuQcgQfJtmZiicZOWIOoMENaQrHJoJqywUmiy2WCetAAStkIKJaDuvo5rQ%2Bv0TpwkMzhM%2FgL0xQnLqOVoFYOCP2I7tF3sLt3kfjlMo%2FmrlEZb4ZXTyIQDVPKpQoqUkg0RucmPJkg1t7LctdhLmVzGELgV%2BoEboghBZeyOfJdh4llegnMFMlNfTi2hVKKcqmCrJRrKK3xXY%2BSaxBoE0cqJrNZLlwcQ0qLXE6zVpUYps2FT8e4lc1iS0WgTUqege96aKWolGsNyQKouT7lmT9wSmuUc%2FfZYCpO9SUI3QpxMwVA6K5zqi9BevEq6%2BG%2F%2BKsrFG5PEB86AY8lm40yEBDUiR99g8J3HvXxK%2FRunuTs0R68dDfTtyYB2L9vP2dfWMSd%2B4q%2F7ivWeo6RPPYmVNYajCc5bEAlyqthWoLIaWYhb1C0txE7fZ5zE5JzE5LY6fMU7W0s5A0ipxnTEii39rieeBobGj6D72ENjxK0trP84xfoNUV%2FKsbPX14EoD0V4%2B6aIl%2BIcE6MYr2yD%2Boe2jCeArXWlFfL3L83T6ajjbbODNHmHdhvv0%2B59Igf3n0LIRpCZrQi2D%2BCvfs42nYwDYOVQpF8rsDLPS%2Bhtca0LAu0pnNjO%2FFEHKEVZjyBSDWjm1L45ugzkjRmRzeGE0eHAUIrEqkknabEMAwsy8K8nr2FYRmkmpJEStHwXIPWICXCtBvveFLks%2FOg1GMTBBqNISXzlUWuZ28htuwc1Bs7O3EsC6X1M%2B99cpR%2BfhbPb2hACoEfBDzM5fgfXPANdAR%2FXxkAAAAASUVORK5CYII%3D)
![Bukkit 1.21.1](https://img.shields.io/badge/Bukkit-1.21.1-4CAF50?style=for-the-badge&logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABMAAAAUCAYAAABvVQZ0AAAEpUlEQVR42l2U3YtcdxnHP7%2BX8zJzZnZeMtndbNJWullDVyXpNi%2B2phOvtFiC0CgIVXpRe1EsgghVwf9A9MoLUYMI5kLUikgDoVEK1Wjj1rRJ0013k467STfN7uzLzOzMnDPnnN%2FjRVpS%2Fdw8F88LPHz5fhWgAOEjPO9h3%2Fr%2FEhEHonHcQysEcYjozOVHSNNLH%2BsqC0i5vOuAte5kfzTK90%2Funpl9YNKIYLTRULo3LTuCUcZEUYE3rr333MLy6lIUFg24c1tbW1csYLXOPmeN9yNfa2qlAs988RgiCi%2F0YArQd4%2B5FUegAyYnG3z7J79%2B3tMGazWjUZYDC8oLomuPPnJ%2F5WtPHWzcvp5IZWNHf2ZlxdQfnqD8UA0enUApkJGDi3eIVwb03umwPvdInuzZ5fbOBOqnvzy%2F%2Bfs%2FXtyyvmcOdHoxC4trzJVL3FcNqE7UqMwUKUxZZL2Lqgaosg%2BfCAhIsWuKKO%2BZD9Zy83ov5c6dzrgfeOOqXq%2FHaZr6vV6szn7rIMcf30f82P0k%2FRGj7Rj9l1twoIqa3YUYhd%2BOqSztsPXXFV69ssY33lwhiooSBP5Id7td3Ww21aVLF%2FnZFeGx757j8c%2F%2Fhn%2F%2B4yZT5YDO%2FDrq323Kb7WZenOdSy%2B3OPrD1%2FjSK9f5laly%2BvTPOXbsqOr3%2B9rmeU61WuXQoUPsO3icnWA3mpClZcefey2W3%2BsylmSUtmM8J7T6KXs%2FvYtkqU3Vs1RrdQLfR0TAGDM8depU3mq1ZH1tTXq9roiIPP3MswKIVy6LCgpiwoKAli8%2F%2BZDI4Afyn%2Bc%2FK%2Be%2FcES%2B8%2BKLcvTIkbxQKAwtEPq%2BT61WY3V1lUIQEAQhLzxY4ckTs8iz30OUBhwZPpPcYuOl13h7f5PWeEgZsJ6ngdCKyN8Hg8HEhQsX9jcaDSlHkfI8j5mZT7K736EzO4sojeQZ4kUEt1KGFzbYmhjjg8CX24tXVRzHLWBVAVQqla8kSfK7M2fOZM1m0zYaDVbX1nn%2F9m0W375y10kILixSXrrMA386zfm5J5jfSbOzL%2F3BKvhmZ2fntAWUtdYXEYwxJEnC8vIylbEx9t%2B3D5NntNttNtptkl6PUalO%2F4mvM0wVpvc%2BxlpQygOUBkQp5UQkExFJ05ROp4OxlmqtRr1ep1gs4kRIk4RYFIPqOLm24HIRyAAHiAZwzgVKKRtFkR0bG0MphdZ3DZllGc45lAguCKjdWebob39MfWcDXYysBisiIYABKJVKfefc1Y2NjU%2FdvHmzdvjwYZfEseoPBqRpSq%2FXo9vtko4SMhSj8X3u5Xeuq8vX3m31tre%2Fr415dTgcrhuAwWCwORqN3lhYWPhqv9%2Ffe%2FLkSbrdrk6SBK01nU6Hza0tsiQhth6DqQfd2XOvyNXLby3ESfLCcDhc5164oJvNpi0WixPWWjM%2FP4%2BIsGfPHhqNBoVCgSzLKEYRlSii5hlKxdAUCoWJEydO2I8%2BVB%2FP0TAMn56enj4%2BPT39XL1ep1wuK6UU29vbbG5uorVGRMRay%2BLi4i9u3LjxtziOz3wowP9gPqxzYRg6Y0yqlMqVUrm1Ng%2BCIPd9P%2Fd9Pw2CwAFz%2F7fHfwHi0SECx9QSSwAAAABJRU5ErkJggg%3D%3D)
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
