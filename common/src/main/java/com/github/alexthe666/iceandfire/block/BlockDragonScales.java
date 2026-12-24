package com.github.alexthe666.iceandfire.block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import java.util.function.Consumer;
import com.github.alexthe666.iceandfire.item.BlockItemWithTooltip;
import net.minecraft.world.item.component.TooltipDisplay;

import net.minecraft.world.item.Item;
import com.github.alexthe666.iceandfire.enums.EnumDragonEgg;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.List;

public class BlockDragonScales extends Block implements BlockItemWithTooltip.Tooltip, IDragonProof {
    EnumDragonEgg type;

    public BlockDragonScales(EnumDragonEgg type) {
        super(
            dev.vladeezyy.iceandfire.platform.Registrar.blockProps()
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .dynamicShape()
                .strength(30F, 500)
                .sound(BlockSoundSets.STONE)
                .requiresCorrectToolForDrops()
        );

        this.type = type;
    }


    // 26.x: blocks have no tooltips, the item asks for it (BlockItemWithTooltip)
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Item.TooltipContext worldIn, TooltipDisplay display, Consumer<Component> tooltip, @NotNull TooltipFlag flagIn) {
        tooltip.accept(Component.translatable("dragon." + type.toString().toLowerCase()).withStyle(type.color));
    }
}
