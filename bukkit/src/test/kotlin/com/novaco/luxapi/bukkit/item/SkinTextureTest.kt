package com.novaco.luxapi.bukkit.item

import org.bukkit.profile.PlayerTextures.SkinModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Base64

/**
 * Checks how base64 skin values are read.
 */
class SkinTextureTest {

    private val address = "http://textures.minecraft.net/texture/abc123"

    private fun parse(json: String) =
        BukkitItemBuilder.parseSkin(Base64.getEncoder().encodeToString(json.toByteArray()))

    @Test
    fun `reads the address and the arm model`() {
        val classic = parse("""{"textures":{"SKIN":{"url":"$address"}}}""")
        assertEquals(address, classic?.first.toString())
        assertEquals(SkinModel.CLASSIC, classic?.second)

        val slim = parse("""{"textures":{"SKIN":{"url":"$address","metadata":{"model":"slim"}}}}""")
        assertEquals(SkinModel.SLIM, slim?.second)
    }

    @Test
    fun `invalid values have no skin`() {
        assertNull(BukkitItemBuilder.parseSkin("not base64!"))
        assertNull(parse("not json"))
        assertNull(parse("{}"))
        assertNull(parse("""{"textures":{"SKIN":{}}}"""))
        assertNull(parse("""{"textures":[]}"""))
    }
}
