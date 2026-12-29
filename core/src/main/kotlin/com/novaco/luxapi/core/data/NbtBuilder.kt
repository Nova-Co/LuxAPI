package com.novaco.luxapi.core.data

import net.minecraft.nbt.CompoundTag

/**
 * A small fluent builder over [CompoundTag], for hand-assembling NBT without the
 * verbose `putX` call chain. Complements [PersistentDataUtils] for item-stored data.
 */
class NbtBuilder {

    private val tag = CompoundTag()

    /**
     * Stores a text under [key], replacing an earlier value.
     */
    fun putString(key: String, value: String) = apply { tag.putString(key, value) }

    /**
     * Stores a whole number under [key], replacing an earlier value.
     */
    fun putInt(key: String, value: Int) = apply { tag.putInt(key, value) }

    /**
     * Stores a decimal number under [key], replacing an earlier value.
     */
    fun putDouble(key: String, value: Double) = apply { tag.putDouble(key, value) }

    /**
     * Stores a boolean under [key], replacing an earlier value.
     */
    fun putBoolean(key: String, value: Boolean) = apply { tag.putBoolean(key, value) }

    /**
     * Stores a list of whole numbers under [key], replacing an earlier value.
     */
    fun putIntArray(key: String, value: IntArray) = apply { tag.putIntArray(key, value) }

    /**
     * Stores another tag under [key], replacing an earlier value.
     */
    fun putTag(key: String, value: CompoundTag) = apply { tag.put(key, value) }

    /**
     * Returns the tag. It is not a copy, so later calls on this builder change it too.
     */
    fun build(): CompoundTag = tag
}
