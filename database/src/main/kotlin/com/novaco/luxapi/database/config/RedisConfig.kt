package com.novaco.luxapi.database.config

import com.novaco.luxapi.commons.config.LuxConfig
import com.novaco.luxapi.commons.config.annotation.Comment
import com.novaco.luxapi.commons.config.annotation.Config

/**
 * Connection settings for [com.novaco.luxapi.database.LuxDatabase.useRedis].
 */
@Config("redis.yml")
@Comment("Configure your Redis connection here.")
class RedisConfig : LuxConfig() {

    @Comment("The hostname or IP address of the Redis server")
    var host: String = "127.0.0.1"

    @Comment("The port of the Redis server")
    var port: Int = 6379

    @Comment("The username. Leave empty if Redis only asks for a password")
    var username: String = ""

    @Comment("The password. Leave empty if Redis has none")
    var password: String = ""

    @Comment("The number of the Redis database, usually 0 to 15")
    var database: Int = 0

    @Comment("Whether to encrypt the connection. The server needs a certificate that Java trusts")
    var ssl: Boolean = false

    @Comment("Put in front of every key. Servers that should share data need the same prefix")
    var keyPrefix: String = "luxapi"
}
