package com.novaco.luxapi.cobblemon.toast

import com.cobblemon.mod.common.api.toast.Toast
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack

/**
 * Shows a Cobblemon toast with one call. For a toast with a progress bar or changing text, change the
 * [Toast] that [sendToast] returns.
 */
object ToastManager {

    /**
     * Constructs a [Toast] from [title]/[description]/[icon], shows it to every
     * player in [players], and — if [expireAfterSeconds] is given — schedules its
     * automatic [Toast.expire] via Cobblemon's own [Toast.expireAfter]. Returns the
     * [Toast] in case the caller wants to mutate or expire it manually instead.
     */
    fun sendToast(
        players: Collection<ServerPlayer>,
        title: Component,
        description: Component,
        icon: ItemStack = ItemStack.EMPTY,
        expireAfterSeconds: Float? = null
    ): Toast {
        val toast = Toast(title, description, listOf(icon))
        toast.addListeners(*players.toTypedArray())
        expireAfterSeconds?.let { toast.expireAfter(it) }
        return toast
    }
}
