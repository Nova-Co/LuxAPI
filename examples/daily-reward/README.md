# Daily Reward

A small, complete mod built with LuxAPI, for Fabric and NeoForge. Copy from it, or start from it.

- `/daily` opens a menu. A click on the diamond pays 100 coins, once every 24 hours.
- Each caught Pokemon pays 5 coins.
- `/daily reload` reads `config/dailyreward/daily.yml` again. It needs the permission `dailyreward.reload`.

## Build it

It is its own Gradle build and has no wrapper, so run it with the one in the root of this repository. Java 21 is required. The first command puts LuxAPI into `build/m2`, where the example looks for it.

```bash
./gradlew publishToMavenLocal -Dmaven.repo.local="$PWD/build/m2"
./gradlew -p examples/daily-reward build
```

The mods are `fabric/build/libs/daily-reward-fabric-1.0.0.jar` and `neoforge/build/libs/daily-reward-neoforge-1.0.0.jar`. They need Cobblemon 1.8.4. On Fabric they also need Fabric API and Fabric Language Kotlin, on NeoForge Kotlin for Forge.

On Windows, run the commands in Git Bash and write `$(pwd -W)` instead of `$PWD`.

To try the mod, put the finished jar into the `mods` folder of a server. `runServer` and `runClient` are not set up: `:neoforge:runServer` does not find LuxAPI, and `:fabric:runServer` loads the mod, but Cobblemon's battle engine lacks a library there.

## Which file shows what

| File | Shows |
|---|---|
| `fabric/build.gradle`, `neoforge/build.gradle` | How LuxAPI gets into the jar |
| `build.gradle` | The libraries that LuxAPI needs |
| `gradle/check-jar.gradle` | A check that fails the build if the jar is wrong |
| `DailyRewardFabric`, `DailyRewardNeoForge` | How the mod starts on each loader (`InitializationTask`) |
| `fabric.mod.json` | The `luxapi:init` entrypoint. NeoForge needs no entry |
| `DailyRewardMod` | Loading the config, opening the shared database, registering everything |
| `DailyConfig` | A config file with comments and limits |
| `Wallet`, `DailyRewards` | Data saved for each player, and rules that need no Minecraft |
| `DailyMenu` | A menu with clicks |
| `DailyCommand` | A command with a sub-command and a permission |
| `CatchBonus` | A Cobblemon hook |
| `common/src/test` | Unit tests with a fake server and players (`testing`) |

## Why the jars are nested

LuxAPI lies in the mod as whole jars (`include`), not as unpacked classes. The loader then keeps one copy for all mods. If two NeoForge mods unpack it, the server does not start.

One copy also means one database for all mods. `DailyRewardMod.openDatabase` therefore opens it only if no other mod has, and keeps it in `config/luxapi`.

## Use it as a start for your mod

1. Copy this folder. Add a Gradle wrapper of version 8.14.4.
2. To take LuxAPI from Maven Central, remove the whole `exclusiveContent` block in `build.gradle` and the line `luxapi_repo` in `gradle.properties`. Nesting on NeoForge needs LuxAPI 1.11.0 or newer.
3. Replace `dailyreward` everywhere: the package, `mod_id` and `maven_group` in `gradle.properties`, the config folder and the id `dailyreward:wallet` in `DailyRewardMod`, the permission in `DailyCommand`, and the package path in `gradle/check-jar.gradle`.
4. Change `rootProject.name` in `settings.gradle`, and the name, author and license in `gradle.properties`.
