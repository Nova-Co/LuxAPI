package com.novaco.luxapi.core.chat

import net.minecraft.advancements.Advancement
import net.minecraft.advancements.AdvancementHolder
import net.minecraft.advancements.AdvancementProgress
import net.minecraft.advancements.AdvancementType
import net.minecraft.advancements.CriteriaTriggers
import net.minecraft.advancements.Criterion
import net.minecraft.advancements.critereon.ImpossibleTrigger
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import java.util.UUID

/**
 * Shows the advancement pop-up to a player without a registered advancement.
 * The client gets a finished advancement and is told to remove it right away, so it never appears in
 * the advancement screen and the saved advancements of the player do not change.
 */
object ToastUtils {

    private const val CRITERION = "impossible"

    /**
     * Shows a toast to [player].
     *
     * @param icon The item shown in the toast.
     * @param title The text in the toast.
     * @param description Not shown in the toast itself.
     */
    fun sendToast(player: ServerPlayer, icon: ItemStack, title: Component, description: Component = Component.empty()) {
        val holder = buildHolder(icon, title, description)
        val progress = AdvancementProgress().apply {
            update(holder.value().requirements())
            grantProgress(CRITERION)
        }
        player.connection.send(ClientboundUpdateAdvancementsPacket(false, listOf(holder), emptySet(), mapOf(holder.id() to progress)))
        player.connection.send(ClientboundUpdateAdvancementsPacket(false, emptyList(), setOf(holder.id()), emptyMap()))
    }

    private fun buildHolder(icon: ItemStack, title: Component, description: Component): AdvancementHolder {
        val advancement = Advancement.Builder.advancement()
            .display(icon, title, description, null, AdvancementType.TASK, true, false, true)
            .addCriterion(CRITERION, Criterion(CriteriaTriggers.IMPOSSIBLE, ImpossibleTrigger.TriggerInstance()))
            .build(ResourceLocation.fromNamespaceAndPath("luxapi", "toast/" + UUID.randomUUID()))
        return advancement
    }
}
