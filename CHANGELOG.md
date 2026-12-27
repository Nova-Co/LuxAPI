# Changelog

All notable changes to LuxAPI are tracked here, in-repo, so version history is discoverable without needing access to any external chat/notification channel. Format loosely follows [Keep a Changelog](https://keepachangelog.com/); versions match the root `build.gradle.kts` `version` field.

Per-release detail (when a release warrants more than a summary line) lives in `changelogs/<version>.md`. Day-to-day development history and in-progress work is tracked in [`TODO.md`](TODO.md) — this file is the release-facing summary, not a duplicate of it.

## [1.10.1] - Unreleased

- GUIs now run on one shared engine in `commons`, with a `gui(...) { }` DSL, panes with per-player pages, working next/previous buttons, `onClose`, per-item `cooldown`/`singleClick`/`async`, and ready-made `GuiScreens` (confirm, select one, select many, number, toggle). Existing builders and constructors still work.
- Moving from one GUI to another no longer closes the first one on the client, so the cursor stays in place for any size, and the new title is always shown.
- Fixed GUI bugs: paged items ignored clicks, one viewer's page changed every viewer's screen, items and click handlers from the previous GUI stayed behind, `customModelData` was ignored on Fabric and NeoForge, items could be pulled out by double click (all platforms) or pushed in by shift click and drag (Bukkit), and animations never resumed after reopening.
- Changed: `NeoForgeGui.itemsMap` (protected) is gone; use `getItem`/`setItem`. The slots of a paged area only show its pages, so a static item placed there is no longer visible. Async animation items are placed on the main thread.
- Added `Attributes`: save plain Kotlin classes per player or shared by a group, without SQL, with `edit`/`read` for offline players and an `onLoad` callback. `LuxDatabase.init(config, dataFolder)` sets up the database in one call, and `LuxDatabase.shutdown()` saves and closes it.
- Added `DataStore` (text by key) and `ServerStopEvent` to `commons`, and `PersistentAttribute.onLoaded()`.
- Fixed `PersistentAttribute` data loss: on SQLite, loading through `service.query` kept the defaults; a quick rejoin could load old data; nothing was saved when a Fabric or NeoForge server stopped.
- Fixed `PokemonPersistenceBridge` saving and loading, which always failed. Call `saveToDatabaseAsync` on the main thread.
- Fixed lost Pokemon: `PokemonSerializer`, `toBase64String` and `GlobalTradeManager` listings stored no data, so a random Pokemon came back. Data saved by an affected version is empty and cannot be recovered; loading it now returns null, as does any other data Cobblemon cannot read.
- Added `GlobalTradeManager.getActiveListings()`. Before, a mod had no way to get the listing ID that `purchaseListing` and `cancelListing` need.
- Fixed `GlobalTradeManager` losing every listed Pokemon when the server restarted. Listings are now kept in the world save, without a database.
- Fixed `GlobalTradeManager.purchaseListing` losing the Pokemon and the buyer's money when the economy service threw while paying the seller. The buyer is now refunded and the listing stays for sale, also when the service refuses the payment; before, the sale went through and the seller got nothing.
- Fixed boss rewards: a boss gave no reward and fired no defeat event when its battle started in the same tick it was spawned with LuxAPI.
- Changed: SQL errors inside `loadData`/`saveData` now throw instead of returning an empty result, so a failed load leaves `isLoaded` false. Both run on LuxAPI's own database threads instead of through `DatabaseService.executeAsync`. The migrations table can now be created on MySQL.
- Added H2 (`type: H2`), Redis for `Attributes` (`LuxDatabase.useRedis(RedisConfig())`), and `DatabaseDialects` to register other SQL databases. The H2 driver and the Redis client `jedis` are not bundled; the error names the dependency if one is missing.
- Changed: an unknown `type` in `database.yml` is now an error that lists the supported types; before, LuxAPI tried to connect to MySQL.
- Fixed the first login to MySQL 8 with its default settings, which failed with "Public Key Retrieval is not allowed". Changed: `type: MYSQL` now encrypts the connection when the server supports it, without checking the certificate. A server that only offers TLS 1.0 or 1.1 no longer connects; turn on TLS 1.2 there, or turn TLS off.
- Fixed `ConfigService.load`, which always failed for `DatabaseConfig` and `DiscordConfig`. A config class now needs only `@Config`; nested classes still need `@ConfigSerializable`.
- Fixed: a stopping server did not wait for attribute saves when you registered your own `DataStore`.
- Commands: nested sub-commands (`@SubCommand("npc edit")`), classes as sub-command groups, `@Arg` with defaults, optional and greedy arguments and fixed suggestions, `@Async`, `"quoted text"`, `@s`, and `Long`, `Double`, `Float`, `Boolean` and enum arguments. Mistakes now show the usage line, and every message can be translated under `luxapi.command.*`.
- Commands, sub-commands and suggestions are hidden from senders who may not use them.
- Fixed commands: a class with only `@SubCommand` methods could not be registered, `LuxPlayer` senders and arguments never worked on Bukkit, the console got no suggestions on Fabric and NeoForge, and an unknown player name reached the command as null on Fabric and NeoForge.
- Changed: extra arguments are now an error, so a custom injector that reads several words needs `@Arg(greedy = true)`. A mistyped sub-command no longer runs a main method that takes no arguments. On Bukkit the sender of a player's command is a `BukkitLuxPlayer` instead of a `BukkitCommandSender`.
- `LuxPlayer` can now teleport, show timed titles and action bar messages, play sounds, run commands as the player, close the open screen, and save and restore the inventory, on Fabric, NeoForge and Bukkit. `PlayerManager.getPlayer(...)` can be called directly.
- Fixed players: titles did nothing on Fabric and NeoForge, a `LuxPlayer` kept pointing at the dead player after a respawn, and a player who rejoined within two seconds could be dropped from the cache.
- Changed: the catch, defeat, level-up, evolution and egg-hatch hooks in `HookManager` now fire; before, they never did. `getPlayer` returns null right after a player leaves, and `LuxPlayer.parent` can return a new object after a respawn.
- Messages, titles, action bars, kick reasons and all GUI texts now translate `&` and `&#RRGGBB` color codes on every platform. Added `LuxPlayer.freeSlots`, `@TabComplete(OtherPlayers::class)` to suggest everyone except the sender, and panes inside panes.
- Fixed startup: LuxAPI did not start by itself on NeoForge although the README said so, and both loaders crashed with `NoClassDefFoundError` when Cobblemon was missing. Calling `LuxNeoForgeInitializer(modEventBus)` yourself still works, and a second start does nothing.
- Fixed on Fabric: `PlayerQuitEvent` could run on a network thread when a player closed the game. It now always runs on the server thread. `fabric.mod.json` also shows the real version instead of `${version}`, and `:fabric:runServer` starts again. `MinecraftPlayerManager.getTrackedPlayers()` lists players who have not been logged out yet.
- Fixed on Bukkit: a plugin could not start without PlaceholderAPI, `initPackage` and `CommandScanner` found nothing inside a plugin jar, `BukkitItemBuilder.skullTexture` had no effect, and the scheduler kept every finished task in memory.
- Fixed on Bukkit: players still online when the server stops now get one `PlayerQuitEvent`, sent before `ServerStopEvent`.
- Changed: a text such as "R&D" now shows `&D` as a color; write "R & D", or call `stripColors()` on text typed by players. `stripColors()` also removes `&` codes. `TextUtils.format` keeps an `&` that does not start a code. `onEntityDamaged` and `onEntityInteract` are gone from `LuxNeoForgeInitializer`.
- Maven coordinates changed: the group is now `io.github.nova-co` (was `com.novaco.luxapi`). Kotlin/Java source packages (`com.novaco.luxapi.*`) are unchanged, so only dependency declarations in consumer builds need updating.
- Publishing now targets Maven Central through the `com.vanniktech.maven.publish` plugin, with a manual/release-triggered `publish.yml` workflow that builds and tests before publishing.
- README usage and dependency instructions updated for the new coordinates.

## [1.10.0] - 2026-09-08

- Cobblemon 1.8.0 coverage (Phase 16): `TMManager`, Alpha Pokémon support, habitat query/interceptor, `BattleInterceptor.onBattleFlee`, and NPC `PartyCompositionManager`/`useComposition`.
- `cobblemon` module library-quality audit and fix pass (Phase 17): a raw-mutation IV/EV bug in `WildPokemonBuilder`, a thread-safety bug in `SwarmManager`, a dead `BossHpSynchronizer.tick()` wiring gap, a missing `ObservableSubscription` return on `ApricornManager`, a `PartyManager`/`PCStorageManager` duplication, missing `HookManager` unregister methods, and a slf4j logging pass across 8 files.
- See `changelogs/1.10.0.md` for the full detail.

## [1.4.0] - Unreleased

- Added the `discord` module: a JDA-based bot API (lifecycle wrapper, slash command framework, button/modal registry, JDA→`EventBus` bridge, role/user helpers). Primitives only — no bundled linking/role-sync/notification features.
- See `changelogs/1.4.0.md` for the full detail.

## [1.2.5] - Unreleased

- Module cleanup pass (Phase 13): removed the empty `discord` module stub, fixed `bukkit`'s shaded-jar artifact name colliding with `economy`'s real `LuxEcoCore` product name, guarded `LuxConfig.reload()` against clobbering non-persisted subclass fields, added a log warning for `LootManager.distribute()` on an unregistered loot ID, and synced this file's/README's version references.
- See `changelogs/1.2.5.md` for the full detail.

## [1.2.4] and earlier

No per-version changelog was kept before this file was introduced. See `TODO.md` for the authoritative phase-by-phase history (Phases 1–12 complete) and `git log` for commit-level detail.
