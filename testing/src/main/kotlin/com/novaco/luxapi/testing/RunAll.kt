package com.novaco.luxapi.testing

/**
 * Runs every step even if some of them throw. Then throws the first error, with the others as
 * suppressed exceptions.
 */
internal fun runAll(steps: List<() -> Unit>) {
    var failure: Throwable? = null
    steps.forEach { step ->
        try {
            step()
        } catch (e: Throwable) {
            val first = failure
            if (first == null) failure = e else if (first !== e) first.addSuppressed(e)
        }
    }
    failure?.let { throw it }
}
