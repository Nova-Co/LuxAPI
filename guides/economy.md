# Economy

[All guides](../README.md#guides)

`LuxEcoCore` is a small Bukkit plugin that holds one `LuxEconomyCore` provider. A bridge plugin connects it to a real economy, and other code reads it from `LuxEconomyManager`.

```groovy
dependencies {
    compileOnly "io.github.nova-co:economy:1.11.0"
}
```

`1.11.0` is not released yet, see [Installation](../README.md#installation).

> [!IMPORTANT]
> Use `compileOnly`. `LuxEcoCore` provides these classes at runtime, and a shaded copy is a different class from the one other plugins use. Add `depend: [LuxEC]` to your `plugin.yml`.

```kotlin
class VaultProvider(private val vault: Economy) : LuxEconomyCore {

    override fun getBalance(playerUuid: UUID) = vault.getBalance(Bukkit.getOfflinePlayer(playerUuid))

    override fun deposit(playerUuid: UUID, amount: Double) = CompletableFuture.completedFuture(
        vault.depositPlayer(Bukkit.getOfflinePlayer(playerUuid), amount).transactionSuccess()
    )

    override fun withdraw(playerUuid: UUID, amount: Double) = CompletableFuture.completedFuture(
        vault.withdrawPlayer(Bukkit.getOfflinePlayer(playerUuid), amount).transactionSuccess()
    )
}

LuxEconomyManager.registerProvider(VaultProvider(vault))

val balance = LuxEconomyManager.getProvider().getBalance(playerUuid)
```
