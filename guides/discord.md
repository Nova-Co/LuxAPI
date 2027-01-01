# Discord

[All guides](../README.md#guides)

Add `io.github.nova-co:discord:1.11.0` and `net.dv8tion:JDA:6.0.0-rc.5`.

`1.11.0` is not released yet, see [Installation](../README.md#installation).

```kotlin
@DiscordCommand(name = "ping", description = "Check the bot")
class PingCommand {

    @DiscordCommandHandler
    fun handle(event: SlashCommandInteractionEvent) {
        event.reply("Pong").queue()
    }
}

val commands = DiscordCommandManager().apply { register(PingCommand()) }
val bot = DiscordBot(ConfigService.load(DiscordConfig::class.java, dataFolder), commands)

bot.start()
```

`start()` blocks until the bot is connected, so call it off the main thread. Call `bot.shutdown()` when your mod stops. Keep the token in `discord.yml` private.
