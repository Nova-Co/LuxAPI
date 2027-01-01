# Config files

[All guides](../README.md#guides)

```kotlin
@Config("shop.yml")
class ShopConfig : LuxConfig() {
    @Comment("How many items a player can buy at once")
    @Range(min = 1.0, max = 64.0)
    var stackLimit: Int = 16

    @NotBlank
    var title: String = "Shop"

    @Pattern("[a-z_]+")
    var currency: String = "coins"
}

val config = ConfigService.load(ShopConfig::class.java, dataFolder)

config.onReload { rebuildMenu() }
if (!config.tryReload()) sender.sendMessage("The config has a mistake, see the log")
```

- The first load creates the file with the defaults. Field names become keys such as `stack-limit`.
- A file that breaks a rule is refused and stays as it was. The error names the file, the key and the value.
- `tryReload` keeps the old values if the file is refused. `reload` does too, but throws.
- A nested class needs `@ConfigSerializable`. Rules work in it as well.

<details>
<summary><b>Rules across fields, and files from older versions</b></summary>

Both are functions of your config class:

```kotlin
override fun validate() {
    require(minPrice <= maxPrice) { "min-price is above max-price" }
}

override fun migrations() = listOf(
    ConfigMigration(1, "rename name to title") { root ->
        root.node("title").set(root.node("name").raw())
        root.removeChild("name")
    }
)
```

- Each step runs once per file, from the lowest version up. The file keeps its version in the key `config-version`, and a file without it has version 0.
- The old file is kept beside the new one, for example as `shop.yml.v0.bak`.
- If a step throws, the config does not load and the file stays as it was.
- If you ship a default file with `@Config(resource = ...)`, write the current `config-version` in it.
- `root` is a node from Configurate. To write a step, add `compileOnly("org.spongepowered:configurate-yaml:4.1.2")` to your build. `@ConfigSerializable` comes from there too.

</details>

## Rules in config files

Server owners write a rule such as `level > 50 and biome == plains` in a config file, and you turn it into a function. You decide which variables a rule may use:

```kotlin
val shopRules = ConditionParser<ServerPlayer> {
    number("level") { it.experienceLevel }
    text("biome") { biomeOf(it) }
    flag("sneaking") { it.isShiftKeyDown }
}

@Config("shop.yml")
class ShopConfig : LuxConfig() {
    var legendaryShop: String = "level > 50 and biome == plains"

    override fun validate() {
        shopRules.parse(legendaryShop)
    }
}

val config = ConfigService.load(ShopConfig::class.java, dataFolder)
var canBuy = shopRules.parse(config.legendaryShop)
config.onReload { canBuy = shopRules.parse(config.legendaryShop) }

if (canBuy(player)) openShop(player)
```

- A mistake throws a `ConditionException` that names the problem and its position. Parsing in `validate` refuses the file, so a typo never reaches a player.
- Numbers compare with `==`, `!=`, `>`, `>=`, `<` and `<=`, and texts with `==` and `!=`. A flag stands alone: `sneaking` or `not sneaking`.
- `not` binds before `and`, and `and` before `or`. Use parentheses to group: `(sneaking or level > 5) and biome == plains`.
- Put a value with spaces in quotes: `biome == "dark forest"`. Upper and lower case are the same everywhere.
- A text variable that returns `null` has no value: `==` is false and `!=` is true.

`biomeOf` and `openShop` stand for your own code.
