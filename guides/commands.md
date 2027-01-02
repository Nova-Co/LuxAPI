# Commands

[All guides](../README.md#guides)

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

## Permissions

```kotlin
if (LuxPermissions.has(sender, "mymod.heal.others")) { }
```

The installed permission provider (for example LuckPerms) is asked first. If it has no opinion, the operator level applies: 4 for players, 2 for console and command blocks. A blank node or a failing checker is denied.

<details>
<summary><b>Details: per-platform backends and custom checkers</b></summary>

| Platform | Backend | Notes |
|---|---|---|
| Fabric | `fabric-permissions-api` (comes with the nested `fabric` jar. If you unpack LuxAPI, see [Start LuxAPI](../README.md#1-start-luxapi)) | Provider rules apply to players, console and command blocks. With LuckPerms on Fabric, implicit wildcards are enabled by default, so granting `mymod.shop` also grants `mymod.shop.npc` unless denied. |
| NeoForge | `PermissionAPI` | Console and command blocks use operator level 2. For LuckPerms on NeoForge 1.21.1, use `5.4.150` (`5.4.140` rejects player joins; `5.4.158+` do not start on 1.21.1). |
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
