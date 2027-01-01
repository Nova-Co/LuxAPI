# Helpers

[All guides](../README.md#guides)

## Scheduler

```kotlin
LuxAPI.getScheduler().runLater(20L) { println("Runs 1 second later") }
LuxAPI.getScheduler().runRepeating(0L, 20L) { println("Runs every second") }
```

## Items and Brigadier (`core`)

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
