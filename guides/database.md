# Database

[All guides](../README.md#guides)

SQLite is the default and needs no setup.

```kotlin
if (!ServiceManager.has(DatabaseService::class.java)) {
    LuxDatabase.init(DatabaseConfig(), File(configFolder, "luxapi"))
}

data class Wallet(var coins: Long = 0, var gems: Int = 0)

val wallets = Attributes.player("mymod:wallet") { Wallet() }
    .onLoad { player, wallet -> player.sendMessage("You have ${wallet.coins} coins") }

wallets[player]?.let { it.coins += 50 }
wallets.edit(uuid) { coins += 100 }
wallets.read(uuid).thenAccept { println(it.coins) }
```

Fabric and NeoForge mods that nest LuxAPI share one copy of it, and so one database:

- Open it only if no other mod has, as above. A second `LuxDatabase.init(config, dataFolder)` closes the first database.
- Keep it in `config/luxapi`. Then it is the same file whichever mod starts first, and removing a mod loses nothing.
- Start every attribute id with the name of your mod.
- If mods open it with different settings, the first one wins.
- MySQL and MariaDB need their driver in your jar as well, see "Choosing a database".

A Bukkit plugin has its own copy of LuxAPI. It calls `LuxDatabase.init(DatabaseConfig(), dataFolder)` with its own data folder.

Reading and changing values:

- `wallets[player]` is for online players and is `null` while the data loads.
- `edit` and `read` work for anyone, online or offline. `edit` saves right away and is undone if the block throws.

Data shared by several players:

```kotlin
val guilds = Attributes.shared("mymod:guild", { player -> guildIdOf(player) }) { Guild() }

guilds[player]?.let { it.bank += 10 }
guilds.refresh(player)
```

<details>
<summary><b>Saving rules</b></summary>

- Values are saved when the player leaves, every 5 minutes if they changed (`Attributes.autoSaveTicks`), and when the server stops.
- Read and change values on the main thread. `onLoad`, `edit` and `read` already run there.
- If loading fails, the error is logged, the value stays `null`, and the stored data is not overwritten.
- Fields you add later start with their default. Use simple fields: numbers, text, `UUID`, lists, maps and other plain classes.
- On Bukkit, call `LuxDatabase.shutdown()` from `onDisable()`. If you create the `DatabaseService` yourself, keep it open until the server has stopped.

</details>

<details>
<summary><b>Changing saved data</b></summary>

A new field needs nothing. For any other change, such as a renamed field, add an upgrade step:

```kotlin
data class Wallet(var balance: Long = 0)

val wallets = Attributes.player("mymod:wallet", listOf(
    AttributeMigration(1, "rename coins") { json -> json.add("balance", json.remove("coins")) }
)) { Wallet() }
```

- Each value is upgraded when it loads, from the lowest version up. New values start at the highest version. `Attributes.shared` takes the same list.
- The version is stored in the JSON as `luxapi:version`. Keep old steps, and do not remove the list again: a value with a version does not load without it.
- If a step throws, the error is logged, the value stays `null`, and the stored data is not changed.
- Steps cannot be undone, and an older version of your mod cannot load newer data. Tell server owners to back up the database before they update.
- Steps work for classes and for maps with simple keys, not for lists and single values.
- `json` is a Gson `JsonObject`. Minecraft includes Gson. If your build does not find it, add `compileOnly("com.google.code.gson:gson:2.10.1")`.

</details>

<details>
<summary><b>Your own SQL tables</b></summary>

Use `PersistentAttribute` when data must be queried by column, for example for a ranking. Create its table with `MigrationRunner.register`, before you call `LuxDatabase.init`.

```kotlin
class PlayerWallet(uuid: UUID) : PersistentAttribute(uuid) {
    var coins: Long = 0

    override fun loadData(service: DatabaseService) {
        coins = service.query("SELECT coins FROM wallets WHERE uuid = ?").bind(uuid)
            .map { it.getLong("coins") }.executeOne() ?: 0
    }

    override fun saveData(service: DatabaseService) {
        service.update(
            "INSERT INTO wallets (uuid, coins) VALUES (?, ?) ON CONFLICT (uuid) DO UPDATE SET coins = excluded.coins"
        ).bind(uuid, coins).execute()
    }

    override fun onLoaded() { }
}

PersistentAttributes.registerAttribute(PlayerWallet::class.java)

val wallet = luxPlayer.getAttribute<PlayerWallet>()
```

- `ON CONFLICT` is for SQLite and needs `uuid` to be the primary key. H2 and MySQL use `ON DUPLICATE KEY UPDATE`.
- Do not use `REPLACE INTO` for a table that others reference: it deletes the row first, and with it every child row that uses `ON DELETE CASCADE`.
- On SQLite, foreign keys are off while a migration runs, so you can rebuild a table. `ON DELETE CASCADE` does nothing there. A migration that leaves broken references is rolled back.

To store other text by key, use the `DataStore` service from `commons`. `LuxDatabase.init` registers an SQL implementation, and you can register your own.

</details>

<details>
<summary><b>SQLite</b></summary>

- While the server runs, the newest data is in `lux_data.db-wal`, so do not copy the files then: the copy can be incomplete or broken. To back up, stop the server first, or run the SQL `VACUUM INTO 'backup.db'`, which is safe at any time.
- Keep the file on a local disk, not on a network drive.
- Reads run at the same time, and writes wait for each other. Inside a transaction, use the same connection for everything: a write on a second one waits for the first and fails after 10 seconds.
- Never relocate `org.sqlite` when you shade LuxAPI. Its native library only works under the original package name.

</details>

<details>
<summary><b>Choosing a database</b></summary>

Load `database.yml` so server owners can pick with `type`:

```kotlin
if (!ServiceManager.has(DatabaseService::class.java)) {
    val folder = File(configFolder, "luxapi")
    LuxDatabase.init(ConfigService.load(DatabaseConfig::class.java, folder), folder)
}
```

| `type` | Data is kept in | Add to your mod |
|---|---|---|
| `SQLITE` (default) | a local file | nothing |
| `H2` | a local file | `com.h2database:h2:2.6.260` |
| `MYSQL` | a server | `com.mysql:mysql-connector-j:9.3.0` |
| `MARIADB` | a server | `org.mariadb.jdbc:mariadb-java-client:3.3.3` |

Nest these jars with `include`, as in [Installation](../README.md#mods-fabric-and-neoforge). That is tested on a live server only for SQLite. If you shade LuxAPI into a Bukkit plugin, the MySQL and MariaDB drivers come along by themselves.

H2 and MySQL cannot undo a `CREATE TABLE` when a migration fails, so put each one in its own `Migration`.

`MYSQL` encrypts the connection when the server supports it, but does not check the certificate. MySQL 8 users with the default login (`caching_sha2_password`) need this, so leave TLS on in the server. A server that only offers TLS 1.0 or 1.1 cannot be used: turn on TLS 1.2, or turn TLS off. `MARIADB` does not encrypt.

Another database is described once and registered before `init`:

```kotlin
object PostgresDialect : DatabaseDialect("POSTGRESQL", "org.postgresql.Driver", "org.postgresql:postgresql") {
    override val createDataTable = super.createDataTable.replace("LONGTEXT", "TEXT")
    override val saveData = "INSERT INTO luxapi_data (namespace, data_key, data, updated_at) VALUES (?, ?, ?, ?) " +
        "ON CONFLICT (namespace, data_key) DO UPDATE SET data = EXCLUDED.data, updated_at = EXCLUDED.updated_at"

    override fun url(config: DatabaseConfig, dataFolder: File) =
        "jdbc:postgresql://${config.host}:${config.port}/${config.databaseName}"
}

DatabaseDialects.register(PostgresDialect)
```

</details>

<details>
<summary><b>Redis</b></summary>

Keep `Attributes` in Redis without changing the code that uses them. Add `redis.clients:jedis:8.1.0` to your mod, without its Gson and SLF4J, which Minecraft already has.

```kotlin
LuxDatabase.useRedis(ConfigService.load(RedisConfig::class.java, dataFolder))
```

- On Fabric and NeoForge this changes the storage for every mod that nests LuxAPI, so only one mod should call it.
- `PersistentAttribute` and migrations still need SQL. Call `LuxDatabase.init(...)` as well.
- Turn on Redis's append-only file and use the `noeviction` policy, or data can be lost on restart or when memory runs out.
- Do not let a player be on two servers that share data at the same moment: the server that saves last wins.

</details>
