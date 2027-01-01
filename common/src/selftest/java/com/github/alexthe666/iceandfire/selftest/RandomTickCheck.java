package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.block.BlockCharedPath;
import com.github.alexthe666.iceandfire.block.BlockFallingReturningState;
import com.github.alexthe666.iceandfire.block.BlockReturningState;
import com.github.alexthe666.iceandfire.block.IafBlockRegistry;
import com.github.alexthe666.iceandfire.entity.EntityGhost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Blocks that work by random ticks, ticked by the game's own tickChunk: what dragons burned turns back, graveyard soil makes
 * ghosts, biolights without support break. In the Nether, where it is never day, above its roof.
 */
final class RandomTickCheck {
    private static final int LOAD = 612;
    private static final int CHECK = 640;
    private static final int CHUNK = 40;
    private static final int Y = 200;
    // about 20 random ticks for each block of a section
    private static final int SPEED = 80_000;
    private static int waited;

    private RandomTickCheck() {
    }

    private static void area(ServerLevel nether, boolean load) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                nether.setChunkForced(CHUNK + x, CHUNK + z, load);
            }
        }
    }

    private static BlockPos at(int x, int y, int z) {
        return new BlockPos((CHUNK << 4) + x, y, (CHUNK << 4) + z);
    }

    /** True while the schedule waits for the chunk */
    static boolean hold(int tick, ServerLevel level) {
        return tick == CHECK && !level.getServer().getLevel(Level.NETHER).isPositionEntityTicking(at(8, Y, 8)) && waited++ < 400;
    }

    static void onTick(int tick, ServerLevel level) {
        if (tick == LOAD) {
            area(level.getServer().getLevel(Level.NETHER), true);
        } else if (tick == CHECK) {
            ServerLevel nether = level.getServer().getLevel(Level.NETHER);
            try {
                check(nether);
            } finally {
                area(nether, false);
            }
        }
    }

    private static void row(ServerLevel nether, int z, BlockState state) {
        for (int x = 0; x < 16; x++) {
            nether.setBlock(at(x, Y - 1, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            // no neighbour updates: only random ticks may change it
            nether.setBlock(at(x, Y, z), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private static int count(ServerLevel nether, int z, Block block) {
        int count = 0;
        for (int x = 0; x < 16; x++) {
            count += nether.getBlockState(at(x, Y, z)).is(block) ? 1 : 0;
        }
        return count;
    }

    private static void check(ServerLevel nether) {
        row(nether, 0, IafBlockRegistry.CHARRED_GRASS.get().defaultBlockState().setValue(BlockReturningState.REVERTS, true));
        row(nether, 2, IafBlockRegistry.FROZEN_STONE.get().defaultBlockState().setValue(BlockReturningState.REVERTS, true));
        row(nether, 4, IafBlockRegistry.CRACKLED_GRAVEL.get().defaultBlockState().setValue(BlockFallingReturningState.REVERTS, true));
        row(nether, 6, IafBlockRegistry.CHARRED_DIRT_PATH.get().defaultBlockState().setValue(BlockCharedPath.REVERTS, true));
        // placed by a player or the world: stays
        row(nether, 8, IafBlockRegistry.CHARRED_STONE.get().defaultBlockState());
        row(nether, 10, IafBlockRegistry.MYRMEX_JUNGLE_BIOLIGHT.get().defaultBlockState());
        row(nether, 12, IafBlockRegistry.GRAVEYARD_SOIL.get().defaultBlockState());
        nether.tickChunk(nether.getChunk(CHUNK, CHUNK), SPEED);

        // grass under nothing stays grass; grass may spread to no other row, they are two apart and not dirt
        int grass = count(nether, 0, Blocks.GRASS_BLOCK) + count(nether, 0, Blocks.DIRT);
        int stone = count(nether, 2, Blocks.STONE);
        int gravel = count(nether, 4, Blocks.GRAVEL);
        int path = count(nether, 6, Blocks.DIRT_PATH);
        int kept = count(nether, 8, IafBlockRegistry.CHARRED_STONE.get());
        SelfTest.check("dragon-burned blocks turn back", grass >= 14 && stone >= 14 && gravel >= 14 && path >= 14 && kept == 16,
                "of 16: grass " + grass + ", stone " + stone + ", gravel " + gravel + ", path " + path + ", placed ones kept " + kept);
        int lights = count(nether, 10, IafBlockRegistry.MYRMEX_JUNGLE_BIOLIGHT.get());
        SelfTest.check("biolights without support break", lights <= 1, lights + " of 16 left");
        List<EntityGhost> ghosts = nether.getEntitiesOfClass(EntityGhost.class, new AABB(at(8, Y, 8)).inflate(48));
        SelfTest.check("ghosts rise from graveyard soil", !ghosts.isEmpty() && ghosts.size() <= 12, ghosts.size() + " ghosts");
        ghosts.forEach(EntityGhost::discard);

        // a block put on a burned path presses it to burned dirt that still turns back
        BlockPos pos = at(8, Y, 14);
        nether.setBlockAndUpdate(pos, IafBlockRegistry.CHARRED_DIRT_PATH.get().defaultBlockState().setValue(BlockCharedPath.REVERTS, true));
        nether.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        nether.getBlockState(pos).tick(nether, pos, nether.getRandom());
        BlockState pressed = nether.getBlockState(pos);
        SelfTest.check("a burned path under a block becomes burned dirt", pressed.is(IafBlockRegistry.CHARRED_DIRT.get()) && pressed.getValue(BlockReturningState.REVERTS), pressed);

        for (BlockPos clear : BlockPos.betweenClosed(at(0, Y - 1, 0), at(15, Y + 1, 15))) {
            nether.setBlock(clear, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
