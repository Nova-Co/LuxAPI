package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.event.EventBus
import com.novaco.luxapi.commons.event.EventSubscription
import com.novaco.luxapi.commons.event.player.PlayerChatEvent
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.scheduler.LuxTask
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The buttons shared by every screen in [GuiScreens]. Replace any of them to translate or restyle it.
 */
data class ScreenButtons(
    val confirm: GuiItem = item("minecraft:lime_dye", "Confirm"),
    val cancel: GuiItem = item("minecraft:barrier", "Cancel"),
    val next: GuiItem = item("minecraft:arrow", "Next"),
    val previous: GuiItem = item("minecraft:arrow", "Previous")
)

/**
 * Ready-made screens for common questions. Each call opens a new screen for one player.
 *
 * Every question is answered exactly once: closing the screen without answering counts as
 * cancelling. After an answer the screen closes by itself, unless the answer opened another GUI.
 */
object GuiScreens {

    private const val MAX_CONTENT_ROWS = 5
    private val pendingInputs = ConcurrentHashMap<UUID, PendingTextInput>()

    /**
     * Asks a yes or no question.
     *
     * @param subject An optional item shown between the two buttons, such as what is being bought.
     */
    fun confirm(
        player: LuxPlayer,
        title: String,
        subject: GuiItem? = null,
        buttons: ScreenButtons = ScreenButtons(),
        onCancel: (LuxPlayer) -> Unit = {},
        onConfirm: (LuxPlayer) -> Unit
    ): Gui {
        val answer = Answer(onCancel)
        return gui(title, rows = 3) {
            setItem(11, answer.button(buttons.confirm, onConfirm))
            subject?.let { setItem(13, it) }
            setItem(15, answer.button(buttons.cancel, onCancel))
            onClose(answer::closed)
        }.also { it.open(player) }
    }

    /**
     * Lets the player pick one of [options], over several pages if needed.
     */
    fun <T> selectOne(
        player: LuxPlayer,
        title: String,
        options: List<T>,
        render: (T) -> GuiItem,
        buttons: ScreenButtons = ScreenButtons(),
        onCancel: (LuxPlayer) -> Unit = {},
        onSelect: (LuxPlayer, T) -> Unit
    ): Gui {
        val answer = Answer(onCancel)
        return optionsScreen(title, options, buttons, hasControls = true, { option ->
            answer.button(render(option)) { onSelect(it, option) }
        }) { controls ->
            setItem(controls + 4, answer.button(buttons.cancel, onCancel))
            onClose(answer::closed)
        }.also { it.open(player) }
    }

    /**
     * Lets the player switch any number of [options] on and off, then confirm.
     *
     * @param render Draws an option; the flag tells whether it is selected.
     * @param selected The options selected at the start.
     * @param onDone Receives the selected options, in the order of [options].
     */
    fun <T> selectMany(
        player: LuxPlayer,
        title: String,
        options: List<T>,
        render: (T, Boolean) -> GuiItem,
        selected: Set<T> = emptySet(),
        buttons: ScreenButtons = ScreenButtons(),
        onCancel: (LuxPlayer) -> Unit = {},
        onDone: (LuxPlayer, Set<T>) -> Unit
    ): Gui {
        val answer = Answer(onCancel)
        val chosen = selected.toMutableSet()
        return optionsScreen(title, options, buttons, hasControls = true, { option ->
            render(option, option in chosen).withHandler { event ->
                if (!chosen.remove(option)) chosen.add(option)
                event.gui.refresh(event.player)
            }
        }) { controls ->
            setItem(controls + 3, answer.button(buttons.confirm) { onDone(it, options.filterTo(linkedSetOf()) { option -> option in chosen }) })
            setItem(controls + 5, answer.button(buttons.cancel, onCancel))
            onClose(answer::closed)
        }.also { it.open(player) }
    }

    /**
     * Lets the player raise or lower a number, then confirm.
     *
     * @param range The values allowed. The number never leaves it.
     * @param steps How much each button pair changes the number, from 1 to 4 pairs.
     * @param render Draws the current number.
     */
    fun number(
        player: LuxPlayer,
        title: String,
        initial: Int,
        range: IntRange,
        steps: List<Int> = listOf(1, 10),
        render: (Int) -> GuiItem = { item("minecraft:paper", it.toString()) },
        buttons: ScreenButtons = ScreenButtons(),
        onCancel: (LuxPlayer) -> Unit = {},
        onDone: (LuxPlayer, Int) -> Unit
    ): Gui {
        require(!range.isEmpty()) { "The range must not be empty" }
        require(steps.size in 1..4 && steps.all { it > 0 }) { "Use 1 to 4 steps, all above 0" }
        val answer = Answer(onCancel)
        var value = initial.coerceIn(range)

        fun change(amount: Int): (GuiClickEvent) -> Unit = { event ->
            value = (value.toLong() + amount).coerceIn(range.first.toLong(), range.last.toLong()).toInt()
            event.gui.setItem(13, render(value))
            event.gui.refresh(event.player)
        }

        return gui(title, rows = 3) {
            setItem(13, render(value))
            steps.forEachIndexed { index, step ->
                setItem(12 - index, item("minecraft:red_dye", "-$step", onClick = change(-step)))
                setItem(14 + index, item("minecraft:lime_dye", "+$step", onClick = change(step)))
            }
            setItem(21, answer.button(buttons.confirm) { onDone(it, value) })
            setItem(23, answer.button(buttons.cancel, onCancel))
            onClose(answer::closed)
        }.also { it.open(player) }
    }

    /**
     * Shows on/off switches that take effect at once and stay open until the player leaves.
     *
     * @param isOn Reads the current state of a setting.
     * @param render Draws a setting; the flag tells whether it is on.
     * @param onToggle Stores the new state of a setting.
     */
    fun <T> toggle(
        player: LuxPlayer,
        title: String,
        settings: List<T>,
        isOn: (T) -> Boolean,
        render: (T, Boolean) -> GuiItem,
        buttons: ScreenButtons = ScreenButtons(),
        onToggle: (LuxPlayer, T, Boolean) -> Unit
    ): Gui = optionsScreen(title, settings, buttons, hasControls = false, { setting ->
        render(setting, isOn(setting)).withHandler { event ->
            onToggle(event.player, setting, !isOn(setting))
            event.gui.refresh(event.player)
        }
    }) {}.also { it.open(player) }

    /**
     * Asks [player] to type a line of text in chat. Closes any open container first, sends
     * [prompt], and captures the player's next chat message without broadcasting it.
     *
     * Every prompt ends exactly once on the main server thread: with [onInput] when the player
     * replies, or with [onCancel] when they type [cancelKeyword] (case-insensitive), disconnect,
     * let [timeoutMillis] elapse, or start another [textInput] prompt.
     *
     * @param prompt The message sent to the player when the prompt starts.
     * @param cancelKeyword Word that cancels the prompt, matched case-insensitively. Pass `null` to disable.
     * @param timeoutMillis How long to wait before cancelling. Pass `0` for no timeout.
     */
    fun textInput(
        player: LuxPlayer,
        prompt: String,
        cancelKeyword: String? = "cancel",
        timeoutMillis: Long = 30_000L,
        onCancel: (LuxPlayer) -> Unit = {},
        onInput: (LuxPlayer, String) -> Unit
    ) {
        require(timeoutMillis >= 0) { "timeoutMillis must not be negative" }
        val uuid = player.uniqueId
        pendingInputs.remove(uuid)?.cancel(player)

        if (player.hasOpenContainer) player.closeInventory()
        if (prompt.isNotEmpty()) player.sendMessage(prompt)

        val pending = PendingTextInput(uuid, onCancel)
        pendingInputs[uuid] = pending

        pending.chatSub = EventBus.subscribe<PlayerChatEvent> { event ->
            if (event.player.uniqueId != uuid) return@subscribe
            if (!pending.finish()) return@subscribe
            event.isCancelled = true
            val cancelled = cancelKeyword != null && event.message.trim().equals(cancelKeyword, ignoreCase = true)
            LuxAPI.getScheduler().run {
                if (cancelled) onCancel(event.player) else onInput(event.player, event.message)
            }
        }

        pending.quitSub = EventBus.subscribe<PlayerQuitEvent> { event ->
            if (event.player.uniqueId != uuid) return@subscribe
            pending.cancel(event.player)
        }

        if (timeoutMillis > 0L) {
            val delayTicks = ((timeoutMillis + 49L) / 50L).coerceAtLeast(1L)
            pending.timeoutTask = LuxAPI.getScheduler().runLater(delayTicks) {
                pending.cancel(player)
            }
        }
    }

    private fun <T> optionsScreen(
        title: String,
        options: List<T>,
        buttons: ScreenButtons,
        hasControls: Boolean,
        render: (T) -> GuiItem,
        controls: PaginatedGuiBuilder.(firstSlot: Int) -> Unit
    ): PaginatedGui {
        val contentRows = ((options.size + 8) / 9).coerceIn(1, MAX_CONTENT_ROWS)
        val isPaged = options.size > MAX_CONTENT_ROWS * 9
        return gui(title, rows = if (hasControls || isPaged) contentRows + 1 else contentRows) {
            pane(0, 0, 9, contentRows) { pages(options, render) }
            if (isPaged) {
                previousButton(contentRows * 9, buttons.previous)
                nextButton(contentRows * 9 + 8, buttons.next)
            }
            controls(contentRows * 9)
        }
    }

    private class Answer(private val onCancel: (LuxPlayer) -> Unit) {
        private val given = AtomicBoolean()

        fun button(look: GuiItem, action: (LuxPlayer) -> Unit): GuiItem = look.withHandler { event ->
            if (given.compareAndSet(false, true)) {
                action(event.player)
                if (event.gui.isViewing(event.player)) event.gui.close(event.player)
            }
        }

        fun closed(player: LuxPlayer) {
            if (given.compareAndSet(false, true)) onCancel(player)
        }
    }

    private class PendingTextInput(
        private val uuid: UUID,
        private val onCancel: (LuxPlayer) -> Unit
    ) {
        private val done = AtomicBoolean()

        @Volatile
        var chatSub: EventSubscription? = null

        @Volatile
        var quitSub: EventSubscription? = null

        @Volatile
        var timeoutTask: LuxTask? = null

        fun finish(): Boolean {
            if (!done.compareAndSet(false, true)) return false
            pendingInputs.remove(uuid, this)
            chatSub?.unsubscribe()
            quitSub?.unsubscribe()
            timeoutTask?.cancel()
            return true
        }

        fun cancel(player: LuxPlayer) {
            if (finish()) onCancel(player)
        }
    }
}
