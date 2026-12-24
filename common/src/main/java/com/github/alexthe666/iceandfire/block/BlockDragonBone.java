package com.github.alexthe666.iceandfire.block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;

import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.NotNull;

public class BlockDragonBone extends RotatedPillarBlock implements IDragonProof {

    public BlockDragonBone() {
        super(
            dev.vladeezyy.iceandfire.platform.Registrar.blockProps()
                .pushReaction(PushReaction.IMMOVEABLE)
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .sound(BlockSoundSets.WOOD)
                .strength(30F, 500F)
                .requiresCorrectToolForDrops()
		);

    }

}
