package com.novaco.luxapi.database.attribute

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.scheduler.LuxTask
import com.novaco.luxapi.database.DatabaseTasks
import com.novaco.luxapi.database.service.DatabaseService
import com.novaco.luxapi.database.service.StrictDatabaseService
import org.slf4j.LoggerFactory
import java.util.UUID

/**
 * Player data with handwritten SQL, for data that must be queried by column, such as rankings.
 * For anything else [Attributes] is simpler.
 *
 * Loads and saves for the same player and class run one after another, off the main thread.
 *
 * @param uuid The unique identifier of the player this data belongs to.
 */
abstract class PersistentAttribute(val uuid: UUID) {

    /**
     * Whether the data was loaded. Stays false if loading failed, and then nothing is saved.
     */
    @Volatile
    var isLoaded: Boolean = false
        protected set

    private val logger = LoggerFactory.getLogger(PersistentAttribute::class.java)
    private var autoSaveTask: LuxTask? = null

    /**
     * Defines the SQL logic to pull data from the database and populate this object.
     * Runs on a database thread, so call blocking methods such as `execute()`.
     *
     * @param service The database to use. Failed queries throw, which marks the load as failed.
     */
    abstract fun loadData(service: DatabaseService)

    /**
     * Defines the SQL logic to push the current state of this object into the database.
     * Runs on a database thread, so call blocking methods such as `execute()`.
     *
     * @param service The database to use. Failed updates throw and are logged.
     */
    abstract fun saveData(service: DatabaseService)

    /**
     * Called on the main thread after the data was loaded. Override to react to it.
     */
    open fun onLoaded() {}

    /**
     * Triggers an asynchronous load operation.
     */
    fun loadAsync() {
        runInOrder("load") { service ->
            loadData(service)
            isLoaded = true
            DatabaseTasks.main.execute(::onLoaded)
        }
    }

    /**
     * Triggers an asynchronous save operation. Does nothing if the data is not loaded.
     */
    fun saveAsync() {
        if (isLoaded) runInOrder("save", ::saveData)
    }

    /**
     * Starts an automatic save timer for this specific attribute. It stops when the player leaves.
     *
     * @param intervalTicks The time between saves in Minecraft ticks (e.g., 6000 for 5 minutes).
     */
    fun enableAutoSave(intervalTicks: Long) {
        autoSaveTask?.cancel()
        autoSaveTask = LuxAPI.getScheduler().runRepeatingAsync(intervalTicks, intervalTicks) {
            saveAsync()
        }
    }

    /**
     * Stops the automatic save timer and forces one final save.
     */
    fun disableAutoSave() {
        autoSaveTask?.cancel()
        autoSaveTask = null
        saveAsync()
    }

    private fun runInOrder(action: String, work: (DatabaseService) -> Unit) {
        val service = LuxAPI.getService<DatabaseService>() ?: return
        DatabaseTasks.inOrder("${javaClass.name}/$uuid") { work(StrictDatabaseService(service)) }
            .whenComplete { _, error ->
                if (error != null) logger.error("Could not {} {} for {}", action, javaClass.simpleName, uuid, error)
            }
    }
}
