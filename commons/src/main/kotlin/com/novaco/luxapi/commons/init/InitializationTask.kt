package com.novaco.luxapi.commons.init

/**
 * Setup code that LuxAPI runs once at startup. Implement [run] in a class with a no-argument constructor.
 *
 * NeoForge finds the class by itself. On Fabric, list it under the `luxapi:init` entrypoint in your
 * `fabric.mod.json`. On Bukkit, pass its package to `LuxBukkitBridge.initialize`. A task that throws
 * does not stop the others.
 */
fun interface InitializationTask : Runnable
