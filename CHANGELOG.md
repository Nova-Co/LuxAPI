# Changelog

All notable changes to LuxAPI are tracked here, in-repo, so version history is discoverable without needing access to any external chat/notification channel. Format loosely follows [Keep a Changelog](https://keepachangelog.com/); versions match the root `build.gradle.kts` `version` field.

Per-release detail (when a release warrants more than a summary line) lives in `changelogs/<version>.md`. Day-to-day development history and in-progress work is tracked in [`TODO.md`](TODO.md) — this file is the release-facing summary, not a duplicate of it.

## [1.11.0] - Unreleased

Some changes need action when you upgrade. See the upgrade notes in [`changelogs/1.11.0.md`](changelogs/1.11.0.md), which also has the full list of changes.

### Changed

- The Maven group is now `io.github.nova-co`. Package names stay the same.
- Mods should nest the LuxAPI jars and not unpack them. Two NeoForge mods that unpack LuxAPI stop the server.
- Players can no longer catch a boss they are fighting.
- `BossBallHandler.joinOngoingBattle` (before: `WorldBossBattleAPI`) is deprecated and always rejects the player, because Cobblemon cannot add anyone to a running battle.
- Commands reject extra arguments, and `&` color codes are translated in every text.
- Chat stays with the server unless a `PlayerChatEvent` listener changes or cancels the message.
- SQL errors in `loadData` and `saveData` now throw, and an unknown database `type` is an error.
- SQLite enforces foreign keys and keeps its newest data in a `-wal` file while the server runs.
- `GuiBuilder.setItem` throws for a slot outside the GUI, and `LuxConfig.save` and `reload` throw for a config without a file.
- API with fixed messages, prices or rule sets is deprecated: `startAgainstNPC`, `forceBattleNPC`, `executeCrashSafeTurn`, `PokemonPriceCalculator`, `SMOGON_OU_RULES` and `DRAFT_LEAGUE_RULES`. The trade system only gets fixes and becomes an optional module in 2.0.
- Names in `core`, `commons`, `cobblemon`, `discord` and `database` have changed, such as `LuxPlayer.parent` to `handle`, `ConfigGuiInterface` to `ConfigMenu` and `BossFxWrapper` to `PokemonEffects`. The old ones are deprecated. Menu files are saved with new keys when they load.
- A listener that throws cancels its Cobblemon event if the event can be canceled without harm, and the boss and AI hooks return a subscription.
- Boss reward ranks use the damage dealt instead of aggro, and `BossHooks.onBossSpawned` only fires for bosses.

### Added

- A shared GUI engine with a `gui(...) { }` DSL, panes, in-place slot/page updates, `onPlayerInventoryClick`, `openWhenIdle`, item `amount`/`glowing`/`skullTexture`, cooldown feedback, and ready-made `GuiScreens` (including `textInput`).
- `Attributes`, which saves plain Kotlin classes without SQL, plus H2, Redis and custom database dialects.
- Upgrade steps for the saved data of `Attributes`.
- Nested sub-commands, `@Arg`, `@Async`, more argument types and translatable messages.
- Teleports, titles, sounds, inventory snapshots and more on `LuxPlayer`, on every platform.
- Cobblemon hooks for battle end, catch rate, shiny chance, experience, EVs, release, send out and held items.
- `subscribeSafely` for any Cobblemon event, a priority on every event hook, and `isCanceled` on the events that can be canceled.
- `GlobalTradeManager.getActiveListings()`.
- A `testing` module with a fake server, players, scheduler and GUIs for the unit tests of your mod.
- `EventBus.subscribe`, which listens to an event with a function.
- `ConditionParser` turns a rule from a config file, such as `level > 50 and biome == plains`, into a function. You declare the variables, and a mistake throws a `ConditionException` that names the position.
- Battle starts and turns that return what went wrong, and a configurable boss damage scoreboard and minion size.

### Fixed

- Pokemon saved with `PokemonSerializer` or listed for trade lost all their data. Data saved by an affected version cannot be recovered.
- Trade listings disappeared on a restart, and a failed payment could cost the buyer their money and the Pokemon.
- Bosses gave no reward when killed outside battle or fought in the tick they spawned, and a one-hit knockout skipped their remaining phases.
- Bosses lost damage dealt outside battle, and their boss bar and phases when their chunk unloaded.
- A boss that despawned left its raid scoreboard and its minions behind.
- Boss bars, scoreboard lines and the names of Pokemon and NPCs showed color codes such as `&c` as text.
- A menu item swapped into the offhand, or moved by the click that closed the menu, stayed visible in the player's inventory as a ghost item.
- `ToastUtils.sendToast` never showed a toast.
- Battles could freeze on the first turn or trap players after a crashed turn.
- `PersistentAttribute` could lose player data.
- Changes were lost when your own `DatabaseService` has auto-commit off.
- `OfflinePlayer` arguments did not find players who had only joined, and a registered `PlayerLookupService` was ignored.
- One slow query blocked every other query on SQLite, and a migration that was registered twice ran twice.
- A failed migration could be saved half done, and async database futures could stay incomplete forever.
- `InventoryUtils.consumeItem` duplicated items when given a negative amount, and the trade system accepted invalid prices.
- LuxAPI replaced all server chat, delivered messages that a mute plugin had blocked, and let players run placeholders through chat.
- LuxAPI announced shiny catches and told battle winners they earned points that do not exist. It no longer sends either message.
- Spawning an NPC turned battles on or off for every NPC of the same class.
- Boss bars were never shown, and one failing listener could cancel the rewards and leave a defeated boss in the world.
- `WildPokemonBuilder.setPermission` and `setDisableExp` had no effect, and `spawn` reported success when the world refused it.
- `BattleRuleManager` species bans and level caps were never applied.
- `LuxConfig.reload()` could read the wrong file and replace the live values with defaults.
- `ChatPaginator` showed raw MiniMessage tags, and one invalid command class stopped `CommandScanner`.
- LuxAPI did not start by itself on NeoForge, and both loaders crashed without Cobblemon.
- Equal scoreboard lines replaced each other, and `RegionUtils.findSafeSpot` accepted lava as ground.
- NeoForge did not find `InitializationTask` classes that inherit the interface from a base class.
- Many smaller fixes to GUIs, commands, players, swarms, NPC battles and Bukkit.

### Known issues

- Cobblemon's own `BattleBuilder.pve` can still freeze when called in the tick a Pokemon spawns. Use `LuxBattleBuilder.startAgainstWild` instead.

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
