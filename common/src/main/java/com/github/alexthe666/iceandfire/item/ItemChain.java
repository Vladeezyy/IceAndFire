package com.github.alexthe666.iceandfire.item;
import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;

import com.github.alexthe666.iceandfire.IafConfig;
import com.github.alexthe666.iceandfire.entity.EntityChainTie;
import com.github.alexthe666.iceandfire.entity.props.ChainData;
import com.github.alexthe666.iceandfire.entity.props.EntityDataProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class ItemChain extends Item {

    private final boolean sticky;

    public ItemChain(boolean sticky) {
        super(dev.vladeezyy.iceandfire.platform.Registrar.itemProps()/*.tab(IceAndFire.TAB_ITEMS)*/);
        this.sticky = sticky;
    }

    /** Reach of the searches for mobs chained to a player or to a mob (a chain pulls back beyond 7 blocks) */
    public static final double CHAIN_SEARCH = 16.0D;

    public static void attachToFence(Player player, Level worldIn, BlockPos fence) {
        attach(player, worldIn, fence, false);
    }

    /**
     * A click at the ground while a mob is on the player's chain, with an empty hand or a chain in it: anchors the chain
     * there. Called on both sides, so that the client does not go on to use the other hand (a torch in it).
     *
     * @return whether the click was one for the chain
     */
    public static boolean attachToGround(Player player, Level worldIn, BlockPos clicked, @Nullable Direction face, ItemStack held) {
        if (!IafConfig.realisticChains || face != Direction.UP || player.isSpectator() || !held.isEmpty() && !(held.getItem() instanceof ItemChain)) {
            return false;
        }
        BlockState state = worldIn.getBlockState(clicked);
        // chests, crafting tables and the like open as usual
        if (state.hasBlockEntity() || state.getMenuProvider(worldIn, clicked) != null) {
            return false;
        }
        // grass and thin snow: the ground below them
        BlockPos pos = state.canBeReplaced() ? clicked : clicked.above();
        return EntityChainTie.canAnchorAt(worldIn, pos) && attach(player, worldIn, pos, true);
    }

    private static boolean attach(Player player, Level worldIn, BlockPos pos, boolean ground) {
        // A chain holds within 7 blocks (ChainData): 16 is enough. 30 and getCapability walked a 60-block cube and gave
        // mod data to every mob in it on any click at a wall
        boolean attached = false;

        for (LivingEntity livingEntity : worldIn.getEntitiesOfClass(LivingEntity.class, new AABB(Vec3.atLowerCornerOf(pos), Vec3.atLowerCornerOf(pos)).inflate(CHAIN_SEARCH))) {
            ChainData chains = EntityDataProvider.getExisting(livingEntity).map(data -> data.chainData).orElse(null);
            if (chains == null || !chains.isChainedTo(player)) {
                continue;
            }
            attached = true;
            // the server ties the knot: the click also fires on the client, where a knot made there has no entity id
            // (26.2 and newer crash on it) and only plays the placement sound a second time
            if (worldIn.isClientSide()) {
                break;
            }
            EntityChainTie knot = EntityChainTie.getKnotForPosition(worldIn, pos);

            if (knot == null) {
                knot = ground ? EntityChainTie.createAnchor(worldIn, pos) : EntityChainTie.createTie(worldIn, pos);
            }

            chains.removeChain(player);
            chains.attachChain(knot);
        }
        return attached;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Item.TooltipContext worldIn, TooltipDisplay display, Consumer<Component> tooltip, @NotNull TooltipFlag flagIn) {
        tooltip.accept(Component.translatable(IafConfig.realisticChains ? "item.iceandfire.chain.desc_0_ground" : "item.iceandfire.chain.desc_0").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("item.iceandfire.chain.desc_1").withStyle(ChatFormatting.GRAY));
        if (sticky) {
            tooltip.accept(Component.translatable("item.iceandfire.chain_sticky.desc_2").withStyle(ChatFormatting.GREEN));
            tooltip.accept(Component.translatable("item.iceandfire.chain_sticky.desc_3").withStyle(ChatFormatting.GREEN));
        }
    }

    @Override
    public @NotNull InteractionResult interactLivingEntity(@NotNull ItemStack stack, @NotNull Player playerIn, @NotNull LivingEntity target, @NotNull InteractionHand hand) {
        // Not on players (tied to a wall they could not walk away) nor on other players' pets
        if (target instanceof Player || com.github.alexthe666.iceandfire.entity.util.IafAttackRules.isForeignPet(target, playerIn)) {
            return InteractionResult.PASS;
        }
        EntityDataProvider.getCapability(target).ifPresent(targetData -> {
            if (targetData.chainData.isChainedTo(playerIn)) {
                return;
            }

            if (sticky) {
                double d0 = CHAIN_SEARCH;
                double i = playerIn.getX();
                double j = playerIn.getY();
                double k = playerIn.getZ();
                List<LivingEntity> nearbyEntities = playerIn.level().getEntitiesOfClass(LivingEntity.class, new AABB(i - d0, j - d0, k - d0, i + d0, j + d0, k + d0));

                if (playerIn.isCrouching()) {
                    targetData.chainData.clearChains();

                    for (LivingEntity livingEntity : nearbyEntities) {
                        EntityDataProvider.getExisting(livingEntity).ifPresent(nearbyData -> nearbyData.chainData.removeChain(target));
                    }

                    return;
                }

                AtomicBoolean flag = new AtomicBoolean(false);

                for (LivingEntity livingEntity : nearbyEntities) {
                    EntityDataProvider.getExisting(livingEntity).ifPresent(nearbyData -> {
                        if (nearbyData.chainData.isChainedTo(playerIn)) {
                            targetData.chainData.removeChain(playerIn);
                            nearbyData.chainData.removeChain(playerIn);
                            nearbyData.chainData.attachChain(target);

                            flag.set(true);
                        }
                    });
                }

                if (!flag.get()) {
                    targetData.chainData.attachChain(playerIn);
                }
            } else {
                targetData.chainData.attachChain(playerIn);
            }

            if (!playerIn.isCreative()) {
                stack.shrink(1);
            }
        });

        return InteractionResult.SUCCESS;
    }

    @Override
    public @NotNull InteractionResult useOn(UseOnContext context) {
        Block block = context.getLevel().getBlockState(context.getClickedPos()).getBlock();

        if (!(block instanceof WallBlock)) {
            return InteractionResult.PASS;
        } else {
            if (!context.getLevel().isClientSide()) {
                attachToFence(context.getPlayer(), context.getLevel(), context.getClickedPos());
            }
            return InteractionResult.SUCCESS;
        }
    }
}
