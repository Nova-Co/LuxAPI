package com.novaco.luxapi.testing

/**
 * A title a [FakeLuxPlayer] was shown. The times are in ticks.
 */
data class SentTitle(
    val title: String,
    val subtitle: String,
    val fadeIn: Int,
    val stay: Int,
    val fadeOut: Int
)
