package com.novaco.luxapi.commons.data

import java.util.concurrent.CompletableFuture

/**
 * Keeps text by namespace and key, so modules can store data without depending on a database.
 *
 * The `database` module registers an SQL implementation in
 * [com.novaco.luxapi.commons.service.ServiceManager]. Register your own to store data elsewhere.
 *
 * Implementations must never block the caller, must run calls for the same namespace and key in
 * the order they were made, and must fail the returned future when the storage fails.
 */
interface DataStore {

    /**
     * Reads the text stored under [key].
     *
     * @param namespace Groups related keys, e.g. `"mymod:wallet"`.
     * @return The stored text, or null if nothing was ever saved.
     */
    fun load(namespace: String, key: String): CompletableFuture<String?>

    /**
     * Stores [data] under [key], replacing what was there.
     */
    fun save(namespace: String, key: String, data: String): CompletableFuture<Void>
}
