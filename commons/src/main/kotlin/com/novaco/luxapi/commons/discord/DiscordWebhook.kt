package com.novaco.luxapi.commons.discord

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.novaco.luxapi.commons.concurrency.AsyncUtils
import org.slf4j.LoggerFactory
import java.io.IOException
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Handles the construction and asynchronous execution of Discord Webhook payloads.
 * Ensures that HTTP requests do not block the main server thread. Requests run on a
 * small dedicated executor (not the JVM-wide common pool) with a bounded connect/read
 * timeout, so a stalled or unreachable Discord endpoint can only ever tie up this
 * module's own thread, never contend with unrelated work elsewhere in the process.
 *
 * @param webhookUrl The destination URL provided by Discord.
 */
class DiscordWebhook(private val webhookUrl: String) {

    companion object {
        /** Max time to wait while establishing the connection to Discord, in milliseconds. */
        private const val CONNECT_TIMEOUT_MS = 5_000
        /** Max time to wait for Discord's response after the request is sent, in milliseconds. */
        private const val READ_TIMEOUT_MS = 5_000
        /** Shared, isolated executor for every [DiscordWebhook] request across the JVM. */
        private val EXECUTOR = AsyncUtils.newExecutor("LuxAPI-Discord")
        private val logger = LoggerFactory.getLogger(DiscordWebhook::class.java)
    }

    private var content: String? = null
    private var username: String? = null
    private var avatarUrl: String? = null
    private val embeds = mutableListOf<DiscordEmbed>()

    /**
     * Sets the raw text message to be sent alongside the webhook.
     *
     * @param content The text message.
     * @return This webhook instance for chaining.
     */
    fun setContent(content: String): DiscordWebhook = apply {
        this.content = content
    }

    /**
     * Overrides the default username of the webhook bot.
     *
     * @param username The custom username to display.
     * @return This webhook instance for chaining.
     */
    fun setUsername(username: String): DiscordWebhook = apply {
        this.username = username
    }

    /**
     * Overrides the default avatar image of the webhook bot.
     *
     * @param avatarUrl The URL of the custom avatar image.
     * @return This webhook instance for chaining.
     */
    fun setAvatarUrl(avatarUrl: String): DiscordWebhook = apply {
        this.avatarUrl = avatarUrl
    }

    /**
     * Attaches a rich embed to the webhook payload.
     * Discord allows a maximum of 10 embeds per message.
     *
     * @param embed The constructed DiscordEmbed.
     * @return This webhook instance for chaining.
     */
    fun addEmbed(embed: DiscordEmbed): DiscordWebhook = apply {
        this.embeds.add(embed)
    }

    /**
     * Old name of [send].
     */
    @Deprecated("Renamed.", ReplaceWith("send()"))
    fun executeAsync() = send()

    /**
     * Sends the message to Discord without blocking the calling thread.
     * Logs an error (via slf4j) if the connection or payload fails.
     */
    fun send() {
        AsyncUtils.runAsync(EXECUTOR) {
            try {
                val url = URL(webhookUrl)
                val connection = url.openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("User-Agent", "LuxAPI-Webhook-Client")
                connection.doOutput = true
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS

                val payload = buildJsonPayload()

                OutputStreamWriter(connection.outputStream).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }

                val responseCode = connection.responseCode
                if (responseCode < 200 || responseCode >= 300) {
                    logger.warn("Failed to send Discord Webhook! Response Code: {}", responseCode)
                }

                connection.disconnect()
            } catch (e: IOException) {
                logger.error("Exception occurred while sending Discord Webhook", e)
            }
        }
    }

    /**
     * Compiles all properties and embeds into a single JSON payload.
     *
     * @return The final JsonObject ready for transmission.
     */
    private fun buildJsonPayload(): JsonObject {
        val payload = JsonObject()

        content?.let { payload.addProperty("content", it) }
        username?.let { payload.addProperty("username", it) }
        avatarUrl?.let { payload.addProperty("avatar_url", it) }

        if (embeds.isNotEmpty()) {
            val embedArray = JsonArray()
            embeds.forEach { embedArray.add(it.toJson()) }
            payload.add("embeds", embedArray)
        }

        return payload
    }
}

/**
 * Old name of [DiscordWebhook].
 */
@Deprecated("Renamed.", ReplaceWith("DiscordWebhook", "com.novaco.luxapi.commons.discord.DiscordWebhook"))
typealias DiscordWebHook = DiscordWebhook
