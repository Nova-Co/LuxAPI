package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.config.gui.action.BackClickAction
import com.novaco.luxapi.commons.config.gui.action.CloseMenuClickAction
import com.novaco.luxapi.commons.config.gui.action.CooldownClickAction
import com.novaco.luxapi.commons.config.gui.action.ExecuteCommandsClickAction
import com.novaco.luxapi.commons.config.gui.action.GiveItemClickAction
import com.novaco.luxapi.commons.config.gui.action.OpenMenuClickAction
import com.novaco.luxapi.commons.config.gui.action.RefreshMenuClickAction
import com.novaco.luxapi.commons.config.gui.action.SendMessageClickAction
import com.novaco.luxapi.commons.config.gui.action.SoundClickAction
import com.novaco.luxapi.commons.config.gui.rule.CooldownDisplayRule
import com.novaco.luxapi.commons.config.gui.rule.PlaceholderConditionDisplayRule
import com.novaco.luxapi.commons.config.gui.rule.RequiresPermissionDisplayRule
import com.novaco.luxapi.commons.config.gui.rule.ToggleDisplayRule
import com.novaco.luxapi.commons.config.serializer.ConfigTypeSerializerRegistry
import com.novaco.luxapi.commons.config.serializer.PolymorphicConfigRegistry

/**
 * Holds the click actions and display rules that menus in a config can use.
 *
 * LuxAPI does not set this up. Call [init] once before you load a config with a [ConfigMenuItem], and set
 * [commandDispatcher], [itemGiver] and [soundPlayer] if your menus run commands, give items or play sounds.
 */
object ConfigGuiRegistries {

    /**
     * The click actions a config can use, by id.
     */
    val clickActions = PolymorphicConfigRegistry<ClickAction>()

    /**
     * The display rules a config can use, by id.
     */
    val displayRules = PolymorphicConfigRegistry<ItemDisplayRule>()

    /** Runs the commands of [ExecuteCommandsClickAction]. Without it, that action does nothing. */
    var commandDispatcher: CommandDispatcher? = null

    /** Gives the item of [GiveItemClickAction]. Without it, that action does nothing. */
    var itemGiver: ItemGiver? = null

    /** Plays the sound of [SoundClickAction]. Without it, that action does nothing. */
    var soundPlayer: SoundPlayer? = null

    private var initialized = false

    /**
     * Registers the built-in click actions and display rules. Call it once before you load a menu.
     * Calling it again does nothing.
     */
    @Synchronized
    fun init() {
        if (initialized) return
        initialized = true

        clickActions.register("close", CloseMenuClickAction::class.java)
        clickActions.register("commands", ExecuteCommandsClickAction::class.java)
        clickActions.register("open_menu", OpenMenuClickAction::class.java)
        clickActions.register("back", BackClickAction::class.java)
        clickActions.register("refresh", RefreshMenuClickAction::class.java)
        clickActions.register("message", SendMessageClickAction::class.java)
        clickActions.register("give_item", GiveItemClickAction::class.java)
        clickActions.register("sound", SoundClickAction::class.java)
        clickActions.register("cooldown", CooldownClickAction::class.java)

        displayRules.register("requires_permission", RequiresPermissionDisplayRule::class.java)
        displayRules.register("placeholder_equals", PlaceholderConditionDisplayRule::class.java)
        displayRules.register("toggle", ToggleDisplayRule::class.java)
        displayRules.register("cooldown", CooldownDisplayRule::class.java)

        ConfigTypeSerializerRegistry.register(ClickAction::class.java, clickActions.serializer(ClickAction::class.java))
        ConfigTypeSerializerRegistry.register(ItemDisplayRule::class.java, displayRules.serializer(ItemDisplayRule::class.java))
    }
}
