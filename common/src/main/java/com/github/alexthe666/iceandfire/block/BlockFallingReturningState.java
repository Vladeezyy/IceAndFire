package com.github.alexthe666.iceandfire.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.NotNull;

public class BlockFallingReturningState extends FallingBlock {

    // Built from mod parameters, not data: the codec only hands out this block
    @Override
    protected @NotNull MapCodec<? extends BlockFallingReturningState> codec() {
        return MapCodec.unit(this);
    }

    public static final BooleanProperty REVERTS = BooleanProperty.create("revert");
    public Item itemBlock;
    private final BlockState returnState;

    public BlockFallingReturningState(float hardness, float resistance, SoundType sound, MapColor color, BlockState revertState) {
        super(
            dev.vladeezyy.iceandfire.platform.Registrar.blockProps()
                .mapColor(color)
                .sound(sound)
                .strength(hardness, resistance)
                .randomTicks()
        );

        this.returnState = revertState;
        this.registerDefaultState(this.stateDefinition.any().setValue(REVERTS, Boolean.FALSE));
    }

    @SuppressWarnings("deprecation")
    public BlockFallingReturningState(float hardness, float resistance, SoundType sound, boolean slippery, MapColor color, BlockState revertState) {
        super(
            dev.vladeezyy.iceandfire.platform.Registrar.blockProps()
                .mapColor(color)
                .sound(sound)
                .strength(hardness, resistance)
                .randomTicks()
        );

        this.returnState = revertState;
        this.registerDefaultState(this.stateDefinition.any().setValue(REVERTS, Boolean.FALSE));
    }

    // only what a dragon has burned, frozen or charged turns back: the others need no random ticks
    @Override
    protected boolean isRandomlyTicking(@NotNull BlockState state) {
        return state.getValue(REVERTS);
    }

    // not tick: Minecraft's randomTick does not call it any more
    @Override
    public void randomTick(@NotNull BlockState state, @NotNull ServerLevel worldIn, @NotNull BlockPos pos, @NotNull RandomSource rand) {
        if (state.getValue(REVERTS) && rand.nextInt(3) == 0) {
            worldIn.setBlockAndUpdate(pos, returnState);
        }
    }


    public int getDustColor(BlockState blkst) {
        return -8356741;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(REVERTS);
    }

    // 26.x: abstract in FallingBlock (the state-only color above is the original's)
    @Override
    public int getDustColor(@NotNull BlockState state, @NotNull net.minecraft.world.level.BlockGetter level, @NotNull net.minecraft.core.BlockPos pos) {
        return this.getDustColor(state);
    }
}
