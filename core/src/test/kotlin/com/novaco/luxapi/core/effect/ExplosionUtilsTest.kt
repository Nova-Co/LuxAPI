package com.novaco.luxapi.core.effect

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.Explosion
import net.minecraft.world.level.ExplosionDamageCalculator
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails

class ExplosionUtilsTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val level = mock(ServerLevel::class.java)
    private val position = Vec3(1.0, 2.0, 3.0)

    private fun arguments() = mockingDetails(level).invocations.single { it.method.returnType == Explosion::class.java }.arguments

    @Test
    fun `an explosion without entity damage still knocks entities back`() {
        ExplosionUtils.explode(level, position, 4f, damagesEntities = false)

        val calculator = arguments().filterIsInstance<ExplosionDamageCalculator>().single()
        assertFalse(calculator.shouldDamageEntity(mock(Explosion::class.java), mock(Entity::class.java)))
        assertEquals(1f, calculator.getKnockbackMultiplier(mock(Entity::class.java)))
        assertEquals(Level.ExplosionInteraction.NONE, arguments().last())
    }

    @Test
    fun `entity damage and block damage are separate options`() {
        ExplosionUtils.explode(level, position, 4f, affectsBlocks = true, damagesEntities = false)

        assertEquals(1, arguments().filterIsInstance<ExplosionDamageCalculator>().size)
        assertEquals(Level.ExplosionInteraction.BLOCK, arguments().last())
    }

    @Test
    fun `entities take damage unless it is turned off`() {
        ExplosionUtils.explode(level, position, 4f)

        assertEquals(emptyList<Any>(), arguments().filterIsInstance<ExplosionDamageCalculator>())
    }
}
