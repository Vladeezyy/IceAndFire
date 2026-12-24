package com.github.alexthe666.iceandfire.block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.NotNull;

public class BlockBurntTorchWall extends WallTorchBlock implements IDreadBlock {

    public BlockBurntTorchWall() {
        super(ParticleTypes.SMOKE, dev.vladeezyy.iceandfire.platform.Registrar.blockProps()
                    .mapColor(MapColor.WOOD)
                    .ignitedByLava()
                    .lightLevel((state) -> 0)
                    .sound(BlockSoundSets.WOOD).noOcclusion().dynamicShape()
                    .overrideLootTable(IafBlockRegistry.BURNT_TORCH.get().getLootTable())
                    .noCollision());
    }

    @Override
    public void animateTick(@NotNull BlockState stateIn, @NotNull Level worldIn, @NotNull BlockPos pos, @NotNull RandomSource rand) {

    }
}