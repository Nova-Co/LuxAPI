package com.novaco.luxapi.core.region

import net.minecraft.SharedConstants
import net.minecraft.core.BlockPos
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class RegionUtilsTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun initMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val start = BlockPos(0, 64, 0)

    private fun levelWith(vararg column: Pair<Int, Block>): ServerLevel {
        val blocks = column.toMap()
        val level = mock(ServerLevel::class.java)
        fun stateAt(pos: BlockPos) = (blocks[pos.y] ?: Blocks.AIR).defaultBlockState()
        `when`(level.getBlockState(any())).thenAnswer { stateAt(it.getArgument(0)) }
        `when`(level.getFluidState(any())).thenAnswer { stateAt(it.getArgument(0)).fluidState }
        `when`(level.isEmptyBlock(any())).thenAnswer { stateAt(it.getArgument(0)).isAir }
        return level
    }

    @Test
    fun `blocks that cannot hold a player are not ground`() {
        val unsafe = listOf(
            Blocks.LAVA, Blocks.WATER, Blocks.SHORT_GRASS, Blocks.TORCH, Blocks.CACTUS, Blocks.OAK_FENCE
        )

        assertEquals(emptyList<Block>(), unsafe.filter { RegionUtils.findSafeSpot(levelWith(63 to it), start) != null })
    }

    @Test
    fun `blocks a player can stand on are ground`() {
        val ground = listOf(
            Blocks.STONE, Blocks.OAK_LEAVES, Blocks.DIRT_PATH, Blocks.FARMLAND, Blocks.OAK_SLAB, Blocks.OAK_STAIRS
        )

        assertEquals(emptyList<Block>(), ground.filter { RegionUtils.findSafeSpot(levelWith(63 to it), start) != start })
    }

    @Test
    fun `the search continues above lava to the next solid block`() {
        val level = levelWith(63 to Blocks.LAVA, 66 to Blocks.STONE)

        assertEquals(BlockPos(0, 67, 0), RegionUtils.findSafeSpot(level, start))
        assertNull(RegionUtils.findSafeSpot(level, start, maxHeight = 3))
    }
}
