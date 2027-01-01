package com.github.alexthe666.iceandfire.block;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.sounds.BlockSoundSet;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.NotNull;

public class BlockReturningState extends Block {
    public static final BooleanProperty REVERTS = BooleanProperty.create("revert");
    private final BlockState returnState;

    public static BlockReturningState builder(float hardness, float resistance, ResourceKey<BlockSoundSet> sound, boolean slippery, MapColor color, NoteBlockInstrument instrument, PushReaction reaction, boolean ignited, BlockState returnToState) {
        BlockBehaviour.Properties props = dev.vladeezyy.iceandfire.platform.Registrar.blockProps().mapColor(color).sound(sound).strength(hardness, resistance).friction(0.98F).randomTicks();

        if (instrument != null) {
            props.instrument(instrument);
        }

        if (reaction != null) {
            props.pushReaction(reaction);
        }

        if (ignited) {
            props.ignitedByLava();
        }

        return new BlockReturningState(props, returnToState);
    }
    public static BlockReturningState builder(float hardness, float resistance, ResourceKey<BlockSoundSet> sound, MapColor color, NoteBlockInstrument instrument, PushReaction reaction, boolean ignited, BlockState returnToState) {
        BlockBehaviour.Properties props = dev.vladeezyy.iceandfire.platform.Registrar.blockProps().mapColor(color).sound(sound).strength(hardness, resistance).randomTicks();

        if (instrument != null) {
            props.instrument(instrument);
        }

        if (reaction != null) {
            props.pushReaction(reaction);
        }

        if (ignited) {
            props.ignitedByLava();
        }

        return new BlockReturningState(props, returnToState);
    }

    public BlockReturningState(BlockBehaviour.Properties props, BlockState returnToState) {
        super(props);
        this.returnState = returnToState;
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

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(REVERTS);
    }
}
