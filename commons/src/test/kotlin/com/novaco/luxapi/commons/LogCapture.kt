package com.novaco.luxapi.commons

import java.io.ByteArrayOutputStream
import java.io.PrintStream

/**
 * Runs [block] and returns everything it logged.
 */
fun captureLogs(block: () -> Unit): String {
    val original = System.err
    val output = ByteArrayOutputStream()
    System.setErr(PrintStream(output, true, "UTF-8"))
    try {
        block()
    } finally {
        System.setErr(original)
    }
    return output.toString("UTF-8")
}
