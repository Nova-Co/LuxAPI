package com.novaco.luxapi.bukkit.item

import com.google.gson.JsonObject
import com.novaco.luxapi.commons.extensions.colorize
import com.novaco.luxapi.commons.json.JsonUtils
import com.novaco.luxapi.commons.json.JsonUtils.getStringOrDefault
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.profile.PlayerTextures
import java.net.URI
import java.net.URL
import java.util.Base64
import java.util.UUID

/**
 * A fluent builder for creating and modifying Bukkit ItemStacks.
 * The Bukkit-side counterpart of [com.novaco.luxapi.core.item.ItemBuilder]'s API shape,
 * adapted to [org.bukkit.inventory.meta.ItemMeta] since Bukkit has no NMS Data Components access.
 */
class BukkitItemBuilder(material: Material, amount: Int = 1) {

    private val itemStack = ItemStack(material, amount)
    private val meta = itemStack.itemMeta
    private val loreLines = mutableListOf<String>()

    /**
     * Sets the amount of the item.
     */
    fun amount(amount: Int): BukkitItemBuilder {
        itemStack.amount = amount
        return this
    }

    /**
     * Sets the custom display name of the item (supports `&` color codes and hex via [colorize]).
     */
    fun name(text: String): BukkitItemBuilder {
        meta?.setDisplayName(text.colorize())
        return this
    }

    /**
     * Adds a single line of lore to the item (supports `&` color codes and hex via [colorize]).
     */
    fun addLore(line: String): BukkitItemBuilder {
        loreLines.add(line.colorize())
        return this
    }

    /**
     * Adds multiple lines of lore at once.
     */
    fun lore(vararg lines: String): BukkitItemBuilder {
        lines.forEach { addLore(it) }
        return this
    }

    /**
     * Sets the CustomModelData integer for resource packs.
     */
    fun customModelData(value: Int): BukkitItemBuilder {
        meta?.setCustomModelData(value)
        return this
    }

    /**
     * Makes the item unbreakable.
     */
    fun unbreakable(isUnbreakable: Boolean = true): BukkitItemBuilder {
        meta?.isUnbreakable = isUnbreakable
        return this
    }

    /**
     * Adds an enchantment at the given level, bypassing normal level/target restrictions.
     */
    fun enchant(enchantment: Enchantment, level: Int): BukkitItemBuilder {
        meta?.addEnchant(enchantment, level, true)
        return this
    }

    /**
     * Hides the given tooltip sections (enchants, attributes, unbreakable, etc.).
     */
    fun flags(vararg flags: ItemFlag): BukkitItemBuilder {
        meta?.addItemFlags(*flags)
        return this
    }

    /**
     * Turns this item into a player head displaying [name]/[uuid]'s skin.
     * Only meaningful when the underlying material is [Material.PLAYER_HEAD].
     */
    fun skullOwner(name: String? = null, uuid: UUID? = null): BukkitItemBuilder {
        val skullMeta = meta as? SkullMeta ?: return this
        val offlinePlayer = when {
            uuid != null -> Bukkit.getOfflinePlayer(uuid)
            name != null -> Bukkit.getOfflinePlayer(name)
            else -> null
        }
        offlinePlayer?.let { skullMeta.owningPlayer = it }
        return this
    }

    /**
     * Turns this item into a player head with a custom base64 skin texture value.
     * Only meaningful when the underlying material is [Material.PLAYER_HEAD].
     * Heads with the same texture stack. A value that is not a valid skin leaves the item unchanged.
     *
     * @param base64Texture The `textures` value of a skin, as listed by head databases.
     */
    fun skullTexture(base64Texture: String): BukkitItemBuilder {
        val skullMeta = meta as? SkullMeta ?: return this
        val (url, model) = parseSkin(base64Texture) ?: return this
        val profile = Bukkit.createPlayerProfile(UUID.nameUUIDFromBytes(url.toString().toByteArray()))
        try {
            profile.setTextures(profile.textures.apply { setSkin(url, model) })
        } catch (_: IllegalArgumentException) {
            return this
        }
        skullMeta.ownerProfile = profile
        return this
    }

    /**
     * Sets a typed value in the item's [org.bukkit.persistence.PersistentDataContainer].
     */
    fun <T, Z : Any> pdc(key: NamespacedKey, type: PersistentDataType<T, Z>, value: Z): BukkitItemBuilder {
        meta?.persistentDataContainer?.set(key, type, value)
        return this
    }

    /**
     * Finalizes and returns the native ItemStack.
     */
    fun build(): ItemStack {
        if (loreLines.isNotEmpty()) {
            meta?.lore = loreLines
        }
        itemStack.itemMeta = meta
        return itemStack
    }

    internal companion object {

        /**
         * Reads the skin address and arm model from a base64 `textures` value, or null if it has none.
         */
        fun parseSkin(base64Texture: String): Pair<URL, PlayerTextures.SkinModel>? = runCatching {
            val json = String(Base64.getDecoder().decode(base64Texture.trim()), Charsets.UTF_8)
            val textures = JsonUtils.parseObject(json)?.get("textures") as? JsonObject
            val skin = textures?.get("SKIN") as? JsonObject ?: return null
            val slim = (skin.get("metadata") as? JsonObject)?.getStringOrDefault("model") == "slim"
            val model = if (slim) PlayerTextures.SkinModel.SLIM else PlayerTextures.SkinModel.CLASSIC
            URI.create(skin.getStringOrDefault("url")).toURL() to model
        }.getOrNull()
    }
}
