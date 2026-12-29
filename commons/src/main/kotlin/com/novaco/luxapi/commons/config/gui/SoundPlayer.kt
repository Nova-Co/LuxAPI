package com.novaco.luxapi.commons.config.gui

import com.novaco.luxapi.commons.player.LuxPlayer

/**
 * Plays sounds for the click action
 * [com.novaco.luxapi.commons.config.gui.action.SoundClickAction]. LuxAPI does not come with one: set
 * [ConfigGuiRegistries.soundPlayer] yourself.
 */
fun interface SoundPlayer {
    /**
     * Plays [sound], a sound id such as `minecraft:ui.button.click`, so that [player] hears it.
     */
    fun play(player: LuxPlayer, sound: String, volume: Float, pitch: Float)
}
