package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.LuxAPI
import com.novaco.luxapi.commons.event.Subscribe
import com.novaco.luxapi.commons.event.player.PlayerQuitEvent
import com.novaco.luxapi.commons.gui.ClickType
import com.novaco.luxapi.commons.gui.Gui
import com.novaco.luxapi.commons.gui.GuiClickEvent
import com.novaco.luxapi.commons.player.LuxPlayer
import org.slf4j.LoggerFactory
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Opens registered menus (see [MenuRegistry]) for a player while tracking navigation, so
 * [BackClickAction][com.novaco.luxapi.commons.config.gui.action.BackClickAction] can return to whatever menu the player came from and
 * [RefreshMenuClickAction][com.novaco.luxapi.commons.config.gui.action.RefreshMenuClickAction] can re-show the current one. This is the entry point
 * [OpenMenuClickAction][com.novaco.luxapi.commons.config.gui.action.OpenMenuClickAction]/[BackClickAction][com.novaco.luxapi.commons.config.gui.action.BackClickAction]/[RefreshMenuClickAction][com.novaco.luxapi.commons.config.gui.action.RefreshMenuClickAction] use — a
 * menu built and opened without going through here (e.g. a command handler's very first
 * `menu.populate(...).build().open(player)`) won't participate in back-navigation or fire
 * [ConfigMenu.onOpen].
 *
 * The back-stack holds the last 32 menus and starts empty again when a menu is opened after the
 * player left the previous one.
 */
object MenuNavigator {

    private class Trail(var menuId: String) {
        val history = ArrayDeque<String>()
        var shownGui: Gui? = null
    }

    private const val MAX_HISTORY = 32
    private val logger = LoggerFactory.getLogger(MenuNavigator::class.java)
    private val trails = ConcurrentHashMap<UUID, Trail>()

    /**
     * Opens [menuId] for [player], pushing the menu they are on, if any, onto their back-stack.
     * An id that is not in [MenuRegistry] is logged and nothing opens.
     */
    fun open(player: LuxPlayer, menuId: String) {
        val menu = find(menuId) ?: return
        val trail = trails.computeIfAbsent(player.uniqueId) { Trail(menuId) }

        if (trail.shownGui == null) {
            trail.history.clear()
        } else if (trail.menuId != menuId) {
            trail.history.addLast(trail.menuId)
            if (trail.history.size > MAX_HISTORY) trail.history.removeFirst()
        }
        trail.menuId = menuId
        show(menu, player, trail)
    }

    /** Returns to whichever menu is on top of [player]'s back-stack, if any. */
    fun back(player: LuxPlayer) {
        val trail = trails[player.uniqueId] ?: return
        val previousId = trail.history.removeLastOrNull() ?: return
        val menu = find(previousId) ?: return
        trail.menuId = previousId
        show(menu, player, trail)
    }

    /** Re-shows [player]'s current menu without touching their back-stack. */
    fun refresh(player: LuxPlayer) {
        val trail = trails[player.uniqueId] ?: return
        val menu = find(trail.menuId) ?: return
        show(menu, player, trail)
    }

    /** Clears navigation state for [player] — call on logout to avoid an unbounded per-player leak. */
    fun clear(player: LuxPlayer) {
        trails.remove(player.uniqueId)
    }

    /**
     * Auto-cleanup on disconnect, same pattern as [com.novaco.luxapi.commons.metadata.PlayerMetadataManager].
     * Only fires once [LuxAPI.init] has registered this object with the event bus.
     */
    @Subscribe
    internal fun onPlayerQuit(event: PlayerQuitEvent) {
        clear(event.player)
    }

    private fun find(menuId: String): ConfigMenu? {
        val menu = MenuRegistry.get(menuId)
        if (menu == null) logger.warn("Menu '{}' is not registered, so it was not opened", menuId)
        return menu
    }

    private fun show(menu: ConfigMenu, player: LuxPlayer, trail: Trail) {
        val builder = if (menu is PaginatedConfigMenu) {
            menu.populatePaginated(LuxAPI.createPaginatedMenu(), player)
        } else {
            menu.populate(LuxAPI.createMenu(), player)
        }

        var opened: Gui? = null
        builder.onClose { if (trail.shownGui === opened) trail.shownGui = null }
        val gui = builder.build()
        opened = gui
        trail.shownGui = gui

        gui.open(player)

        if (menu.onOpen.isNotEmpty()) {
            val event = GuiClickEvent(player, -1, ClickType.UNKNOWN, gui)
            for (action in menu.onOpen) {
                if (!action.handle(event)) break
            }
        }
    }
}
