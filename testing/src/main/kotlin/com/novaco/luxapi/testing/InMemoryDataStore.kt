package com.novaco.luxapi.testing

import com.novaco.luxapi.commons.data.DataStore
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

/**
 * A data store that keeps everything in memory. Every call is done as soon as it returns.
 */
class InMemoryDataStore : DataStore {

    private val stored = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()

    /**
     * Makes every call fail with this error, as if the storage was down. Null turns that off.
     */
    @Volatile
    var failure: Throwable? = null

    /**
     * A copy of everything stored: the text by key, for each namespace.
     */
    val entries: Map<String, Map<String, String>>
        get() = stored.mapValues { (_, texts) -> texts.toMap() }

    override fun load(namespace: String, key: String): CompletableFuture<String?> {
        failure?.let { return CompletableFuture.failedFuture(it) }
        return CompletableFuture.completedFuture(stored[namespace]?.get(key))
    }

    override fun save(namespace: String, key: String, data: String): CompletableFuture<Void> {
        failure?.let { return CompletableFuture.failedFuture(it) }
        stored.computeIfAbsent(namespace) { ConcurrentHashMap() }[key] = data
        return CompletableFuture.completedFuture(null)
    }
}
