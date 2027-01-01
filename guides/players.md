# Players

[All guides](../README.md#guides)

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
