package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.scheduler.LuxTask

/**
 * Builds a [Gui]. Get one from [LuxAPI.createMenu].
 */
@GuiDsl
abstract class GuiBuilder {

    protected var title: String = "Menu"
    protected var rows: Int = 3
    protected val items = mutableMapOf<Int, GuiItem>()

    /**
     * A slot registered via [setAnimatedItem], not yet attached to a built [Gui].
     */
    private data class AnimatedSlot(
        val initialDelay: Long,
        val period: Long,
        val async: Boolean,
        val supplier: () -> GuiItem
    )

    private val animatedItems = mutableMapOf<Int, AnimatedSlot>()
    private val closeHandlers = mutableListOf<(LuxPlayer) -> Unit>()
    private val playerInventoryClickHandlers = mutableListOf<(GuiClickEvent) -> Unit>()

    /**
     * How many pages each page button moves its viewer, by slot.
     */
    internal open val pageSteps: Map<Int, Int> get() = emptyMap()

    /**
     * Sets the display title of the graphical user interface.
     */
    open fun title(title: String): GuiBuilder {
        this.title = title
        return this
    }

    /**
     * Sets the number of rows for the graphical user interface.
     */
    open fun rows(rows: Int): GuiBuilder {
        require(rows in 1..6) { "Rows must be between 1 and 6" }
        this.rows = rows
        return this
    }

    /**
     * Places a specific GUI item into the specified slot. Set the number of rows first.
     *
     * @throws IllegalArgumentException If [slot] is outside the GUI.
     */
    open fun setItem(slot: Int, item: GuiItem): GuiBuilder {
        requireSlot(slot)
        this.items[slot] = item
        return this
    }

    /**
     * True if [slot] lies inside the GUI with its current number of rows.
     */
    internal fun hasSlot(slot: Int): Boolean = slot in 0 until rows * 9

    private fun requireSlot(slot: Int) {
        require(hasSlot(slot)) { "Slot $slot is outside this GUI, whose slots are 0 to ${rows * 9 - 1}" }
    }

    /**
     * Fills the entire border of the GUI with a background item.
     * Calculated based on the current number of rows.
     */
    open fun fillBorder(item: GuiItem): GuiBuilder {
        val totalSlots = rows * 9
        for (i in 0 until totalSlots) {
            val isTopRow = i < 9
            val isBottomRow = i >= totalSlots - 9
            val isLeftColumn = i % 9 == 0
            val isRightColumn = i % 9 == 8

            if (isTopRow || isBottomRow || isLeftColumn || isRightColumn) {
                if (!items.containsKey(i)) {
                    setItem(i, item)
                }
            }
        }
        return this
    }

    /**
     * Short name for [fillBorder].
     */
    open fun border(item: GuiItem): GuiBuilder = fillBorder(item)

    /**
     * Runs [handler] once for each player who leaves the GUI, whether they closed it, moved to
     * another screen or disconnected. A GUI opened from [handler] appears on the next tick.
     */
    open fun onClose(handler: (LuxPlayer) -> Unit): GuiBuilder {
        closeHandlers += handler
        return this
    }

    /**
     * Runs [handler] when a player clicks a slot in their own inventory (`0..8` hotbar, `9..35`
     * main inventory) while this GUI is open. Clicks are cancelled by default while a handler is
     * registered; set [GuiClickEvent.isCancelled] to `false` to allow moving the item within the
     * player's inventory.
     */
    open fun onPlayerInventoryClick(handler: (GuiClickEvent) -> Unit): GuiBuilder {
        playerInventoryClickHandlers += handler
        return this
    }

    /**
     * Fills all empty slots in the current GUI layout with a specific item.
     */
    open fun fillEmpty(item: GuiItem): GuiBuilder {
        for (i in 0 until (rows * 9)) {
            if (!items.containsKey(i)) {
                setItem(i, item)
            }
        }
        return this
    }

    /**
     * Places a slot that updates itself on a repeating schedule, without the caller needing to
     * run its own scheduler loop — e.g. a live leaderboard or auction menu slot. Set the number of
     * rows first.
     *
     * @param slot The target slot.
     * @param period Ticks between updates.
     * @param initialDelay Ticks before the first update. Defaults to [period].
     * @param async Whether updates run on [com.novaco.luxapi.commons.scheduler.LuxScheduler.runRepeatingAsync]
     * instead of the main thread. Only safe if [supplier] does no platform/inventory API calls itself;
     * the item it returns is placed on the main thread.
     * @param supplier Produces the item to display each time the slot updates.
     * @throws IllegalArgumentException If [slot] is outside the GUI.
     */
    open fun setAnimatedItem(
        slot: Int,
        period: Long,
        initialDelay: Long = period,
        async: Boolean = false,
        supplier: () -> GuiItem
    ): GuiBuilder {
        requireSlot(slot)
        setItem(slot, supplier())
        animatedItems[slot] = AnimatedSlot(initialDelay, period, async, supplier)
        return this
    }

    /**
     * Applies close handlers, page buttons and animations to the now-built [gui]. Each platform's
     * `build()` returns the result of this.
     */
    protected fun <G : AbstractGui<*>> finish(gui: G): G {
        gui.configure(closeHandlers.toList(), pageSteps, playerInventoryClickHandlers.toList())
        startAnimations(gui)
        return gui
    }

    /**
     * Schedules the slots registered via [setAnimatedItem] against the now-built [gui]. [finish]
     * already calls this; call it directly only from a builder for a custom [Gui] implementation.
     *
     * An [AbstractGui] runs its animations only while someone is viewing it. For any other [Gui]
     * they start right away and stop for good once [Gui.hasViewers] is false or [Gui.generation]
     * has changed.
     */
    protected fun startAnimations(gui: Gui) {
        if (animatedItems.isEmpty()) return
        val slots = animatedItems.toMap()
        if (gui is AbstractGui<*>) {
            gui.animateWith { schedule(gui, slots) }
        } else {
            schedule(gui, slots)
        }
    }

    private fun schedule(gui: Gui, slots: Map<Int, AnimatedSlot>): List<LuxTask> {
        val scheduler = LuxAPI.getScheduler()
        val startGeneration = gui.generation

        return slots.map { (slot, spec) ->
            var task: LuxTask? = null

            fun place(item: GuiItem) {
                if (!gui.hasViewers()) return
                gui.setItem(slot, item)
                gui.refreshAll()
            }

            val tick = Runnable {
                if (!gui.hasViewers() || gui.generation != startGeneration) {
                    task?.cancel()
                    return@Runnable
                }
                val item = spec.supplier()
                if (spec.async) scheduler.run { place(item) } else place(item)
            }
            val started = if (spec.async) {
                scheduler.runRepeatingAsync(spec.initialDelay, spec.period, tick)
            } else {
                scheduler.runRepeating(spec.initialDelay, spec.period, tick)
            }
            task = started
            started
        }
    }

    /**
     * Finalizes the configuration and builds the platform-specific graphical user interface.
     */
    abstract fun build(): Gui
}