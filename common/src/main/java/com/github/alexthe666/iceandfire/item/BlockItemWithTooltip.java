package com.github.alexthe666.iceandfire.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/** The item of a block with a tooltip: since 1.21.5 a block has none, its item adds it (the colour of the scale blocks) */
public class BlockItemWithTooltip extends BlockItem {
    /** A block that names its variant in the tooltip */
    public interface Tooltip {
        void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag);
    }

    public BlockItemWithTooltip(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    @Deprecated
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull TooltipDisplay display, @NotNull Consumer<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        ((Tooltip) this.getBlock()).appendHoverText(stack, context, display, tooltip, flag);
    }
}
