package com.novaco.luxapi.commons.gui

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.data.CooldownManager
import com.novaco.luxapi.commons.player.LuxPlayer
import com.novaco.luxapi.commons.scheduler.LuxTask
import org.slf4j.LoggerFactory
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The shared engine behind every platform's [Gui]: layout, paging, click handling and viewer
 * tracking. A platform only creates a native surface, draws items on it and shows it.
 *
 * Every viewer has their own page. A GUI with paged panes gives each viewer their own surface;
 * a GUI without them shares one surface between all viewers.
 *
 * Opening, closing and drawing must happen on the main server thread.
 *
 * @param S The native container or inventory items are drawn on.
 * @param title The title shown at the top of the screen.
 * @param rows The number of rows, from 1 to 6.
 * @param initialItems Items by slot. Slots outside the GUI are ignored.
 * @param panes The paged areas of the GUI. Their slots always show the pane's current page.
 */
abstract class AbstractGui<S : Any>(
    val title: String,
    val rows: Int,
    initialItems: Map<Int, GuiItem>,
    panes: List<GuiPane> = emptyList()
) : Gui {

    private class Cell(val pane: GuiPane, val index: Int)

    private class Session<S>(val player: LuxPlayer, val surface: S) {
        @Volatile
        var page: Int = 0

        @Volatile
        var pageItems: Map<Int, GuiItem> = emptyMap()

        val spentCells: MutableSet<Pair<Int, Int>> = ConcurrentHashMap.newKeySet()
    }

    private data class CooldownKey(val player: UUID, val slot: Int, val page: Int)

    private val slots = 0 until rows * 9
    private val pagedPanes = panes.filter { it.isPaged }
    private val cells: Map<Int, Cell> = buildMap {
        pagedPanes.forEach { pane ->
            pane.slots.forEachIndexed { index, slot -> if (slot in slots) put(slot, Cell(pane, index)) }
        }
    }
    private val items = ConcurrentHashMap(initialItems.filterKeys { it in slots })
    private val sessions = ConcurrentHashMap<Any, Session<S>>()
    private val cooldowns = CooldownManager<CooldownKey>()
    private val closeHandlers = CopyOnWriteArrayList<(LuxPlayer) -> Unit>()
    private val playerInventoryClickHandlers = CopyOnWriteArrayList<(GuiClickEvent) -> Unit>()

    @Volatile
    private var pageSteps: Map<Int, Int> = emptyMap()

    @Volatile
    private var animationStarter: () -> List<LuxTask> = { emptyList() }

    @Volatile
    private var animationTasks: List<LuxTask> = emptyList()

    /**
     * The surface shown to the first viewer, and to every viewer when the GUI has no paged panes.
     */
    protected val primarySurface: S by lazy { createSurface().also { paint(it, 0) } }

    /**
     * Creates an empty native surface with [rows] rows.
     */
    protected abstract fun createSurface(): S

    /**
     * Draws [item] on [surface], or empties the slot when [item] is null.
     */
    protected abstract fun draw(surface: S, slot: Int, item: GuiItem?)

    /**
     * True if [player] is online and of this platform's player type.
     */
    protected abstract fun canView(player: LuxPlayer): Boolean

    /**
     * True if the native screen [player] has open right now belongs to this GUI.
     */
    protected abstract fun isShowing(player: LuxPlayer): Boolean

    /**
     * True if [player] currently has any container screen open other than their own inventory.
     */
    protected open fun hasOpenContainer(player: LuxPlayer): Boolean = player.hasOpenContainer

    /**
     * Opens a new native screen for [surface] without closing the current one first, which is
     * what keeps the player's cursor in place.
     */
    protected abstract fun show(player: LuxPlayer, surface: S)

    /**
     * Sends the current contents of the open screen to [player].
     */
    protected abstract fun sync(player: LuxPlayer)

    /**
     * Closes the native screen [player] has open.
     */
    protected abstract fun hide(player: LuxPlayer)

    override fun open(player: LuxPlayer) {
        if (!canView(player)) return
        val viewer = player.handle
        pendingIdleOpens.remove(viewer)?.cancel()
        if (viewer in closingViewers) {
            LuxAPI.getScheduler().run { open(player) }
            return
        }

        val current = sessions[viewer]?.takeIf { isShowing(player) }
        if (current != null) {
            val restarted = Session(player, current.surface)
            sessions[viewer] = restarted
            repaint(restarted)
            sync(player)
            return
        }

        sessions.remove(viewer)
        val session = Session(player, claimSurface())
        sessions[viewer] = session
        repaint(session)
        if (sessions.size == 1) restartAnimations()
        show(player, session.surface)
    }

    override fun openWhenIdle(player: LuxPlayer, timeoutMillis: Long) {
        require(timeoutMillis >= 0) { "timeoutMillis must not be negative" }
        if (!canView(player)) return
        val viewer = player.handle
        pendingIdleOpens.remove(viewer)?.cancel()
        if (!hasOpenContainer(player)) {
            open(player)
            return
        }
        val maxTicks = timeoutMillis / 50L
        if (maxTicks <= 0L) return

        var elapsedTicks = 0L
        lateinit var task: LuxTask
        task = LuxAPI.getScheduler().runRepeating(1L, 1L) {
            if (pendingIdleOpens[viewer] !== task) {
                task.cancel()
                return@runRepeating
            }
            if (!canView(player)) {
                pendingIdleOpens.remove(viewer, task)
                task.cancel()
                return@runRepeating
            }
            if (!hasOpenContainer(player)) {
                pendingIdleOpens.remove(viewer, task)
                task.cancel()
                open(player)
                return@runRepeating
            }
            elapsedTicks++
            if (elapsedTicks >= maxTicks) {
                pendingIdleOpens.remove(viewer, task)
                task.cancel()
            }
        }
        pendingIdleOpens[viewer] = task
    }

    override fun close(player: LuxPlayer) {
        if (!canView(player)) return
        hide(player)
        viewerLeft(player.handle)
    }

    /**
     * Ends the session of [viewer], the native player object, and runs the close handlers. Called
     * by the platform whenever the native screen goes away, for any reason. Safe to call twice.
     */
    fun viewerLeft(viewer: Any) {
        val session = sessions.remove(viewer) ?: return
        if (sessions.isEmpty()) stopAnimations()

        val outermost = closingViewers.add(viewer)
        try {
            closeHandlers.forEach { handler ->
                try {
                    handler(session.player)
                } catch (e: Exception) {
                    logger.error("A close handler of the GUI '{}' failed", title, e)
                }
            }
        } finally {
            if (outermost) closingViewers.remove(viewer)
        }
    }

    /**
     * Handles a click on one of this GUI's own slots: cooldown, single click, the item's handler,
     * then page buttons.
     *
     * @return True if the platform may let the item move, false if the click must be cancelled.
     */
    fun click(player: LuxPlayer, slot: Int, clickType: ClickType): Boolean {
        val session = sessions[player.handle] ?: return false
        val item = itemFor(session, slot) ?: return false
        val pageBefore = session.page
        val itemPage = if (slot in cells) pageBefore else 0

        val cooldownKey = CooldownKey(player.uniqueId, slot, itemPage)
        if (item.cooldownMillis > 0 && cooldowns.isOnCooldown(cooldownKey)) {
            item.onCooldownHandler?.invoke(player, cooldowns.remainingMillis(cooldownKey))
            return false
        }
        if (item.isSingleClick && !session.spentCells.add(slot to itemPage)) return false
        if (item.cooldownMillis > 0) cooldowns.setCooldown(cooldownKey, item.cooldownMillis)

        val event = GuiClickEvent(player, slot, clickType, this)
        val handler = item.clickHandler
        if (handler != null && item.isAsync) {
            LuxAPI.getScheduler().runAsync { handler(event) }
        } else {
            handler?.invoke(event)
        }

        val step = pageSteps[slot]
        if (step != null && sessions[player.handle] === session && session.page == pageBefore) {
            setPage(player, pageBefore + step)
        }
        return !item.isAsync && !event.isCancelled
    }

    /**
     * True if at least one player-inventory click handler is registered on this GUI.
     */
    val hasPlayerInventoryClickHandler: Boolean
        get() = playerInventoryClickHandlers.isNotEmpty()

    /**
     * Handles a click on [slot] (`0..35`) of [player]'s own inventory while this GUI is open.
     *
     * @return True if the platform may let the item move within the player's inventory, false if
     * the click must be cancelled.
     */
    fun clickPlayerInventory(player: LuxPlayer, slot: Int, clickType: ClickType): Boolean {
        if (!sessions.containsKey(player.handle)) return false
        if (playerInventoryClickHandlers.isEmpty()) return true
        val event = GuiClickEvent(player, slot, clickType, this)
        playerInventoryClickHandlers.forEach { it(event) }
        return !event.isCancelled
    }

    /**
     * Moves [player] to [page], counted from 0 and kept within the existing pages. Does nothing if
     * they are not viewing this GUI.
     */
    open fun setPage(player: LuxPlayer, page: Int) {
        val session = sessions[player.handle] ?: return
        session.page = page.coerceIn(0, getTotalPages() - 1)
        repaint(session)
        sync(player)
    }

    /**
     * The page [player] is viewing, counted from 0.
     */
    open fun getCurrentPage(player: LuxPlayer): Int = sessions[player.handle]?.page ?: 0

    /**
     * The number of pages of the longest paged pane, at least 1.
     */
    open fun getTotalPages(): Int = pagedPanes.maxOfOrNull { it.pageCount } ?: 1

    override fun setItem(slot: Int, item: GuiItem) {
        if (slot !in slots) return
        items[slot] = item
        if (slot in cells) return
        draw(primarySurface, slot, item)
        sessions.values.forEach { if (it.surface !== primarySurface) draw(it.surface, slot, item) }
    }

    override fun removeItem(slot: Int) {
        if (slot !in slots) return
        items.remove(slot)
        if (slot in cells) return
        draw(primarySurface, slot, null)
        sessions.values.forEach { if (it.surface !== primarySurface) draw(it.surface, slot, null) }
    }

    override fun clear() {
        items.clear()
        slots.forEach { slot ->
            if (slot !in cells) {
                draw(primarySurface, slot, null)
                sessions.values.forEach { if (it.surface !== primarySurface) draw(it.surface, slot, null) }
            }
        }
    }

    override fun replaceItems(newItems: Map<Int, GuiItem>) {
        items.clear()
        newItems.forEach { (slot, item) -> if (slot in slots) items[slot] = item }
        refreshAll()
    }

    /**
     * Replaces the items of the primary paged pane in place, clamps every viewer's page into the
     * new range, and refreshes all viewers without opening a new screen.
     */
    open fun setPagedItems(items: List<GuiItem>) {
        val pane = pagedPanes.firstOrNull() ?: return
        pane.replaceItems(items)
        refreshAll()
    }

    override fun getItem(slot: Int): GuiItem? = items[slot]

    override fun getItem(player: LuxPlayer, slot: Int): GuiItem? {
        val session = sessions[player.handle] ?: return items[slot]
        return itemFor(session, slot)
    }

    override fun refresh(player: LuxPlayer) {
        if (!canView(player)) return
        val session = sessions[player.handle]
        when {
            session != null -> repaint(session)
            cells.isEmpty() -> paint(primarySurface, 0)
        }
        sync(player)
    }

    override fun refreshAll() {
        if (cells.isEmpty()) {
            paint(primarySurface, 0)
        } else {
            sessions.values.forEach(::repaint)
        }
        sessions.values.forEach { sync(it.player) }
    }

    override fun hasViewers(): Boolean = sessions.isNotEmpty()

    override fun isViewing(player: LuxPlayer): Boolean = sessions.containsKey(player.handle)

    internal fun configure(
        closeHandlers: List<(LuxPlayer) -> Unit>,
        pageSteps: Map<Int, Int>,
        playerInventoryClickHandlers: List<(GuiClickEvent) -> Unit> = emptyList()
    ) {
        this.closeHandlers.addAll(closeHandlers)
        this.pageSteps = pageSteps
        this.playerInventoryClickHandlers.addAll(playerInventoryClickHandlers)
    }

    internal fun animateWith(starter: () -> List<LuxTask>) {
        animationStarter = starter
    }

    private fun itemFor(session: Session<S>, slot: Int): GuiItem? =
        if (slot in cells) session.pageItems[slot] else items[slot]

    private fun claimSurface(): S {
        val shared = cells.isEmpty() || sessions.values.none { it.surface === primarySurface }
        return if (shared) primarySurface else createSurface()
    }

    private fun repaint(session: Session<S>) {
        session.page = session.page.coerceIn(0, getTotalPages() - 1)
        session.pageItems = paint(session.surface, session.page)
    }

    private fun paint(surface: S, page: Int): Map<Int, GuiItem> {
        slots.forEach { slot -> if (slot !in cells) draw(surface, slot, items[slot]) }
        return buildMap {
            cells.forEach { (slot, cell) ->
                val item = cell.pane.itemAt(cell.index, page)
                if (item != null) put(slot, item)
                draw(surface, slot, item)
            }
        }
    }

    private fun restartAnimations() {
        stopAnimations()
        animationTasks = animationStarter()
    }

    private fun stopAnimations() {
        animationTasks.forEach { it.cancel() }
        animationTasks = emptyList()
    }

    private companion object {
        val logger = LoggerFactory.getLogger(AbstractGui::class.java)
        val closingViewers: MutableSet<Any> = ConcurrentHashMap.newKeySet()
        val pendingIdleOpens = ConcurrentHashMap<Any, LuxTask>()
    }
}
