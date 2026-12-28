package com.novaco.luxapi.cobblemon.npc.builder

import com.cobblemon.mod.common.api.npc.NPCClass
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.novaco.luxapi.cobblemon.npc.NPCBuilder
import net.minecraft.SharedConstants
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doCallRealMethod
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@Suppress("DEPRECATION")
class NPCBuilderTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val sharedClass = NPCClass().apply {
        id = ResourceLocation.parse("luxapi:trainer")
        battleConfiguration.simultaneousBattles = true
        battleConfiguration.healAfterwards = false
    }

    @Test
    fun `an NPC without battles does not turn off battles for its class`() {
        sharedClass.battleConfiguration.canChallenge = true
        val npc = npcEntity()

        NPCBuilder(mock()).applyClass(npc, sharedClass)

        assertFalse(npc.getBattleConfiguration().canChallenge)
        assertTrue(sharedClass.battleConfiguration.canChallenge)
    }

    @Test
    fun `an NPC with battles does not turn on battles for its class`() {
        sharedClass.battleConfiguration.canChallenge = false
        val npc = npcEntity()

        NPCBuilder(mock()).enableBattle("luxapi:theme").applyClass(npc, sharedClass)

        assertTrue(npc.getBattleConfiguration().canChallenge)
        assertEquals(ResourceLocation.parse("luxapi:theme"), npc.npc.battleTheme)
        assertFalse(sharedClass.battleConfiguration.canChallenge)
        assertNull(sharedClass.battleTheme)
    }

    @Test
    fun `NPCs of the same class keep separate battle settings`() {
        val trainer = npcEntity()
        val villager = npcEntity()

        NPCBuilder(mock()).enableBattle().applyClass(trainer, sharedClass)
        NPCBuilder(mock()).applyClass(villager, sharedClass)

        assertTrue(trainer.getBattleConfiguration().canChallenge)
        assertFalse(villager.getBattleConfiguration().canChallenge)
    }

    @Test
    fun `battle settings belong to the entity and keep the other values of the class`() {
        val npc = npcEntity()

        NPCBuilder(mock()).enableBattle().applyClass(npc, sharedClass)

        assertNotNull(npc.battle)
        assertTrue(npc.battle!!.canChallenge)
        assertTrue(npc.battle!!.simultaneousBattles)
        assertFalse(npc.battle!!.healAfterwards)
    }

    @Test
    fun `changing the class of a spawned NPC does not reach the shared class`() {
        val npc = npcEntity()
        NPCBuilder(mock()).applyClass(npc, sharedClass)

        npc.npc.battleConfiguration.canChallenge = true

        assertFalse(sharedClass.battleConfiguration.canChallenge)
    }

    private fun npcEntity(): NPCEntity {
        val entity = mock<NPCEntity>()
        val npcField = NPCEntity::class.java.getDeclaredField("npc").apply { isAccessible = true }
        doAnswer { npcField.set(entity, it.getArgument(0)) }.whenever(entity).npc = any()
        doCallRealMethod().whenever(entity).npc
        doCallRealMethod().whenever(entity).battle = anyOrNull()
        doCallRealMethod().whenever(entity).battle
        doCallRealMethod().whenever(entity).getBattleConfiguration()
        return entity
    }
}
