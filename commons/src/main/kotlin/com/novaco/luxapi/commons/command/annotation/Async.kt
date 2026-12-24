package com.novaco.luxapi.commons.command.annotation

/**
 * Runs a command method, or every method of a command class, off the main thread.
 *
 * Arguments are still read on the main thread. Go back with `LuxAPI.getScheduler().run { }` before
 * touching players, worlds or GUIs.
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class Async
