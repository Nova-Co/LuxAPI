package com.novaco.luxapi.database.store

import com.novaco.luxapi.database.service.ManualCommitService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class SqlDataStoreTest {

    @TempDir
    lateinit var folder: File

    @Test
    fun `SQLite keeps saves when auto-commit is off`() = assertKeepsSaves("SQLITE")

    @Test
    fun `H2 keeps saves when auto-commit is off`() = assertKeepsSaves("H2")

    private fun assertKeepsSaves(type: String) {
        ManualCommitService(type, folder).use { service ->
            val store = SqlDataStore(service)
            store.save("a", "key", "1").join()
            store.save("a", "key", "2").join()
            assertEquals("2", store.load("a", "key").join())
        }
        ManualCommitService(type, folder).use { service ->
            assertEquals("2", SqlDataStore(service).load("a", "key").join())
        }
    }
}
