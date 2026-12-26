package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.IafConfig;
import com.github.alexthe666.iceandfire.entity.EntityChainTie;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import com.github.alexthe666.iceandfire.entity.props.ChainData;
import com.github.alexthe666.iceandfire.entity.props.EntityDataProvider;
import com.github.alexthe666.iceandfire.item.IafItemRegistry;
import com.github.alexthe666.iceandfire.item.ItemChain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.UUID;

/**
 * Chains: the click at the ground, a tied dragon that cannot take off next to a free one that does, and a chain whose knot
 * stands in another chunk than the dragon, saved and loaded again.
 */
class ChainTest {
    /** The tied dragon's chunk; its anchor stands in the next one to the east. The free dragon has its own, 3 to the south. */
    private static final ChunkPos TIED_CHUNK = new ChunkPos(520, 500);
    private static final ChunkPos FREE_CHUNK = new ChunkPos(520, 503);
    private static final int FLOOR = 200;
    private static EntityDragonBase tied;
    private static EntityDragonBase free;
    private static LivingEntity tiedTarget;
    private static LivingEntity freeTarget;
    private static UUID tiedId;
    private static UUID anchorId;
    private static int tiedFlew;
    private static int freeFlew;
    private static double farthest;
    private static int waited;

    static ChainData chains(Entity entity) {
        return EntityDataProvider.getCapability(entity).orElseThrow().chainData;
    }

    static boolean hold(int tick, ServerLevel level) {
        return tick == 540 && waited++ < 200 && !(level.isPositionEntityTicking(middle(TIED_CHUNK)) && level.isPositionEntityTicking(middle(FREE_CHUNK)));
    }

    static void onTick(int tick, ServerLevel level) {
        if (tick == 500) {
            IafConfig.realisticChains = true;
            force(level, true);
        } else if (tick == 540) {
            start(level);
        } else if (tick > 540 && tick <= 600) {
            watch();
        } else if (tick == 601) {
            finish(level);
        } else if (tick == 700) {
            SelfTest.check("tied dragon unloaded", level.getEntity(tiedId) == null, "");
            level.setChunkForced(TIED_CHUNK.x(), TIED_CHUNK.z(), true);
        } else if (tick == 800) {
            reloaded(level);
            IafConfig.realisticChains = false;
        }
    }

    private static BlockPos middle(ChunkPos chunk) {
        return chunk.getMiddleBlockPosition(FLOOR + 1);
    }

    private static void force(ServerLevel level, boolean load) {
        level.setChunkForced(TIED_CHUNK.x(), TIED_CHUNK.z(), load);
        level.setChunkForced(FREE_CHUNK.x(), FREE_CHUNK.z(), load);
    }

    private static void start(ServerLevel level) {
        for (ChunkPos chunk : List.of(TIED_CHUNK, FREE_CHUNK)) {
            BlockPos middle = middle(chunk);
            for (int x = -10; x <= 18; x++) {
                for (int z = -10; z <= 10; z++) {
                    level.setBlock(middle.offset(x, -1, z), Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        tied = dragon(level, middle(TIED_CHUNK).east(4));
        free = dragon(level, middle(FREE_CHUNK).east(4));
        // higher than 5 blocks above it: a dragon takes off for such a target at once
        tiedTarget = target(level, middle(TIED_CHUNK).offset(-4, 9, 0));
        freeTarget = target(level, middle(FREE_CHUNK).offset(-4, 9, 0));
        BlockPos at = middle(TIED_CHUNK).east(10);
        EntityChainTie anchor = EntityChainTie.createAnchor(level, at);
        chains(tied).attachChain(anchor);
        tiedId = tied.getUUID();
        anchorId = anchor.getUUID();
        SelfTest.check("anchor in another chunk than the tied dragon", !anchor.chunkPosition().equals(tied.chunkPosition()) && anchor.isAnchor(), anchor.chunkPosition() + " and " + tied.chunkPosition());
        IafConfig.realisticChains = false;
        tied.setHovering(true);
        boolean off = tied.isHovering();
        IafConfig.realisticChains = true;
        tied.setHovering(true);
        boolean on = tied.isHovering();
        SelfTest.check("a tied dragon may fly only with the option off", off && !on, "off " + off + ", on " + on);
        BlockPos tiedWall = wall(level, tied);
        BlockPos freeWall = wall(level, free);
        tied.breakBlocks(true);
        free.breakBlocks(true);
        boolean tiedBroke = level.isEmptyBlock(tiedWall);
        boolean freeBroke = level.isEmptyBlock(freeWall);
        SelfTest.check("a tied dragon leaves the walls next to it, a free one breaks them", !tiedBroke && freeBroke, "tied broke " + tiedBroke + ", free broke " + freeBroke);
        level.removeBlock(tiedWall, false);
        // caught in the air: it comes down
        IafConfig.realisticChains = false;
        tied.setFlying(true);
        IafConfig.realisticChains = true;
        tied.setPos(tied.getX(), tied.getY() + 4, tied.getZ());
    }

    private static EntityDragonBase dragon(ServerLevel level, BlockPos pos) {
        EntityDragonBase dragon = IafEntityRegistry.FIRE_DRAGON.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        dragon.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 90, 0);
        dragon.setAgeInDays(60);
        dragon.setPersistenceRequired();
        level.addFreshEntity(dragon);
        return dragon;
    }

    private static BlockPos wall(ServerLevel level, EntityDragonBase dragon) {
        // a dragon leaves the blocks at the height of its feet
        BlockPos wall = BlockPos.containing(dragon.getBoundingBox().maxX + 0.5, dragon.getY() + 1, dragon.getZ());
        level.setBlock(wall, Blocks.COBBLESTONE_WALL.defaultBlockState(), Block.UPDATE_CLIENTS);
        return wall;
    }

    private static LivingEntity target(ServerLevel level, BlockPos pos) {
        Mob target = net.minecraft.world.entity.EntityTypes.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        target.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        target.setNoAi(true);
        target.setNoGravity(true);
        // it has to last while the dragon attacks it; an invulnerable one is no target on 26.x
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1024);
        target.setHealth(1024);
        target.setPersistenceRequired();
        level.addFreshEntity(target);
        return target;
    }

    private static void watch() {
        tied.setTarget(tiedTarget);
        free.setTarget(freeTarget);
        tiedFlew += tied.isFlying() || tied.isHovering() ? 1 : 0;
        freeFlew += free.isFlying() || free.isHovering() ? 1 : 0;
        for (Entity knot : chains(tied).getChainedTo()) {
            farthest = Math.max(farthest, knot.distanceTo(tied));
        }
    }

    private static void finish(ServerLevel level) {
        // the first tick puts it down
        SelfTest.check("a tied dragon does not take off, a free one does", tiedFlew <= 1 && freeFlew > 20, "tied " + tiedFlew + ", free " + freeFlew + " of 60 ticks, its target " + free.getTarget());
        SelfTest.check("a dragon tied in the air comes down", tied.getY() < FLOOR + 3, tied.position());
        SelfTest.check("the chain holds the dragon", farthest > 0 && farthest < 14, String.format("%.1f blocks at most", farthest));
        tied.setTarget(null);
        tied.setNoAi(true);
        tied.setDeltaMovement(0, 0, 0);
        free.discard();
        tiedTarget.discard();
        freeTarget.discard();
        force(level, false);
    }

    private static void reloaded(ServerLevel level) {
        boolean held = false;
        String detail = "no dragon";
        if (level.getEntity(tiedId) instanceof EntityDragonBase dragon) {
            List<Entity> ends = chains(dragon).getChainedTo();
            held = ends.size() == 1 && ends.get(0).getUUID().equals(anchorId) && ends.get(0) instanceof EntityChainTie tie && tie.isAnchor() && dragon.isHeldDown();
            detail = ends.toString();
            dragon.discard();
            ends.forEach(Entity::discard);
        }
        SelfTest.check("a dragon is still tied after its chunk and the anchor's were loaded again", held, detail);
        level.setChunkForced(TIED_CHUNK.x(), TIED_CHUNK.z(), false);
    }

    /** The click at the ground: what is clicked, with what in the hand. */
    static void clicks(ServerLevel level, ServerPlayer player, BlockPos base, int y, List<Entity> made) {
        BlockPos ground = new BlockPos(base.getX() + 3, y + 12, base.getZ() + 8);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                level.setBlock(ground.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int up = 1; up < 5; up++) {
                    level.setBlock(ground.offset(x, up, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        level.setBlock(ground.offset(1, 1, 0), Blocks.CRAFTING_TABLE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(ground.offset(2, 1, 0), Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(ground.offset(0, 0, 2), Blocks.STONE_SLAB.defaultBlockState(), Block.UPDATE_CLIENTS);
        Mob pig = net.minecraft.world.entity.EntityTypes.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        pig.setPos(ground.getX() - 1.5, ground.getY() + 1, ground.getZ() + 0.5);
        level.addFreshEntity(pig);
        made.add(pig);
        ItemStack chain = new ItemStack(IafItemRegistry.CHAIN.get());
        boolean unled = ItemChain.attachToGround(player, level, ground, Direction.UP, ItemStack.EMPTY);
        chains(pig).attachChain(player);
        boolean byDefault = IafConfig.realisticChains;
        boolean off = ItemChain.attachToGround(player, level, ground, Direction.UP, ItemStack.EMPTY);
        SelfTest.check("realistic chains are off by default: no chains to the ground", !byDefault && !off && chains(pig).isChainedTo(player), "on " + byDefault + ", chained to the ground " + off);
        IafConfig.realisticChains = true;
        boolean wrong = ItemChain.attachToGround(player, level, ground, Direction.UP, new ItemStack(Items.COBBLESTONE))
            || ItemChain.attachToGround(player, level, ground, Direction.NORTH, ItemStack.EMPTY)
            || ItemChain.attachToGround(player, level, ground.offset(1, 1, 0), Direction.UP, ItemStack.EMPTY)
            || ItemChain.attachToGround(player, level, ground.offset(0, 0, 2), Direction.UP, ItemStack.EMPTY);
        SelfTest.check("clicks at the ground that are not for the chain", !unled && !wrong && chains(pig).isChainedTo(player), "no mob led " + unled + ", others " + wrong);

        boolean tied = ItemChain.attachToGround(player, level, ground, Direction.UP, ItemStack.EMPTY);
        List<Entity> ends = List.copyOf(chains(pig).getChainedTo());
        boolean anchored = tied && ends.size() == 1 && ends.get(0) instanceof EntityChainTie tie && tie.isAnchor() && tie.survives() && tie.blockPosition().equals(ground.above());
        // a second chain through snow, with a chain in the hand; a second mob on the first anchor
        chains(pig).attachChain(player);
        boolean snow = ItemChain.attachToGround(player, level, ground.offset(2, 1, 0), Direction.UP, chain);
        ends = List.copyOf(chains(pig).getChainedTo());
        SelfTest.check("a mob chained to the ground, twice", anchored && snow && ends.size() == 2 && !chains(pig).isChainedTo(player), ends);
        chains(pig).attachChain(player);
        ItemChain.attachToGround(player, level, ground, Direction.UP, ItemStack.EMPTY);
        int anchors = level.getEntitiesOfClass(EntityChainTie.class, new net.minecraft.world.phys.AABB(ground).inflate(4)).size();
        level.removeBlock(ground, false);
        boolean falls = ends.get(0) instanceof EntityChainTie tie && !tie.survives();
        SelfTest.check("one anchor a block, none without its ground", anchors == 2 && falls, anchors + " anchors, falls " + falls);
        for (Entity end : ends) {
            end.remove(Entity.RemovalReason.DISCARDED);
        }
        IafConfig.realisticChains = false;
        SelfTest.check("removed anchors free the mob", chains(pig).getChainedTo().isEmpty(), chains(pig).getChainedTo());
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int up = 0; up < 5; up++) {
                    level.setBlock(ground.offset(x, up, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        made.addAll(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(ground).inflate(8)));
    }
}
