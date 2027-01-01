package com.github.alexthe666.iceandfire.block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.NotNull;

public class BlockCharedPath extends net.minecraft.world.level.block.PathBlock {
    public static final BooleanProperty REVERTS = BooleanProperty.create("revert");
    public Item itemBlock;
    public int dragonType;

    public BlockCharedPath(int dragonType) {
        super(net.minecraft.world.level.block.Blocks.DIRT,
            dev.vladeezyy.iceandfire.platform.Registrar.blockProps()
                .mapColor(MapColor.PLANT)
                .pushReaction(PushReaction.POPPED)
                .sound(dragonType != 1 ? BlockSoundSets.GRAVEL : BlockSoundSets.GLASS)
                .strength(0.6F)
                .friction(dragonType != 1 ? 0.6F : 0.98F)
                .randomTicks()
                .requiresCorrectToolForDrops()
		);

        this.dragonType = dragonType;
        //setRegistryName(IceAndFire.MODID, getNameFromType(dragonType));
        this.registerDefaultState(stateDefinition.any().setValue(REVERTS, Boolean.FALSE));
    }

    public static String getNameFromType(int dragonType){
        return switch (dragonType) {
            case 0 -> "chared_dirt_path";
            case 1 -> "frozen_dirt_path";
            case 2 -> "crackled_dirt_path";
            default -> "";
        };
    }

    public BlockState getSmushedState(int dragonType){
        return switch (dragonType) {
            case 0 -> IafBlockRegistry.CHARRED_DIRT.get().defaultBlockState();
            case 1 -> IafBlockRegistry.FROZEN_DIRT.get().defaultBlockState();
            case 2 -> IafBlockRegistry.CRACKLED_DIRT.get().defaultBlockState();
            default -> null;
        };
    }

    // a solid block was put on it: pressed to dirt that turns back as the path would have
    @Override
    public void tick(@NotNull BlockState state, @NotNull ServerLevel worldIn, @NotNull BlockPos pos, @NotNull RandomSource rand) {
        if (!state.canSurvive(worldIn, pos)) {
            worldIn.setBlockAndUpdate(pos, getSmushedState(dragonType).setValue(BlockReturningState.REVERTS, state.getValue(REVERTS)));
        }
    }

    // only what a dragon has burned, frozen or charged turns back: the others need no random ticks
    @Override
    protected boolean isRandomlyTicking(@NotNull BlockState state) {
        return state.getValue(REVERTS);
    }

    @Override
    public void randomTick(@NotNull BlockState state, @NotNull ServerLevel worldIn, @NotNull BlockPos pos, @NotNull RandomSource rand) {
        if (state.getValue(REVERTS) && rand.nextInt(3) == 0) {
            worldIn.setBlockAndUpdate(pos, Blocks.DIRT_PATH.defaultBlockState());
        }
    }

    public BlockState getStateFromMeta(int meta) {
        return this.defaultBlockState().setValue(REVERTS, meta == 1);
    }

    public int getMetaFromState(BlockState state) {
        return state.getValue(REVERTS) ? 1 : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(REVERTS);
    }
}
