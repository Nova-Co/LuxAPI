package com.novaco.luxapi.database.config

import com.novaco.luxapi.commons.config.ConfigService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DatabaseConfigTest {

    @Test
    fun `test default database config values`() {
        val config = DatabaseConfig()

        assertEquals("SQLITE", config.type, "Default database type should be SQLITE.")
        assertEquals("127.0.0.1", config.host, "Default host should be localhost.")
        assertEquals(3306, config.port, "Default port should be 3306.")
        assertEquals("lux_data", config.databaseName, "Default database name should match.")
        assertEquals("root", config.username)
        assertEquals("password", config.password)
    }

    @Test
    fun `database and Redis settings are written to and read from their files`(@TempDir folder: File) {
        ConfigService.load(DatabaseConfig::class.java, folder)
        ConfigService.load(RedisConfig::class.java, folder)
        File(folder, "database.yml").apply { writeText(readText().replace("type: SQLITE", "type: H2")) }
        File(folder, "redis.yml").apply { writeText(readText().replace("ssl: false", "ssl: true").replace("6379", "6380")) }

        assertEquals("H2", ConfigService.load(DatabaseConfig::class.java, folder).type)
        val redis = ConfigService.load(RedisConfig::class.java, folder)
        assertTrue(redis.ssl)
        assertEquals(6380, redis.port)
        assertEquals("luxapi", redis.keyPrefix)
    }

    @Test
    fun `test config values are mutable`() {
        val config = DatabaseConfig()
        config.type = "MYSQL"
        config.port = 3307

        assertEquals("MYSQL", config.type)
        assertEquals(3307, config.port)
    }
}