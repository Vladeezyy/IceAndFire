package com.github.alexthe666.iceandfire.item;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.Position;
import net.minecraft.core.Direction;

import com.github.alexthe666.iceandfire.entity.EntityCockatriceEgg;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class ItemRottenEgg extends Item implements ProjectileItem {

    public ItemRottenEgg() {
        super(dev.vladeezyy.iceandfire.platform.Registrar.itemProps().dispensed(DispenseBehaviorIds.DEFAULT_PROJECTILE));
    }

    @Override
    public @NotNull InteractionResult use(@NotNull Level worldIn, Player playerIn, @NotNull InteractionHand handIn) {
        ItemStack itemstack = playerIn.getItemInHand(handIn);

        if (!playerIn.isCreative()) {
            itemstack.shrink(1);
        }

        worldIn.playSound(null, playerIn.getX(), playerIn.getY(), playerIn.getZ(), SoundEvents.EGG_THROW, SoundSource.PLAYERS, 0.5F, 0.4F / (worldIn.getRandom().nextFloat() * 0.4F + 0.8F));

        if (!worldIn.isClientSide()) {
            EntityCockatriceEgg entityegg = new EntityCockatriceEgg(IafEntityRegistry.COCKATRICE_EGG.get(), worldIn,
                playerIn);
            entityegg.shootFromRotation(playerIn, playerIn.getXRot(), playerIn.getYRot(), 0.0F, 1.5F, 1.0F);
            worldIn.addFreshEntity(entityegg);
        }

        return InteractionResult.SUCCESS;
    }

    /** From a dispenser */
    @Override
    public @NotNull Projectile asProjectile(@NotNull Level level, @NotNull Position position, @NotNull ItemStack stack, @NotNull Direction direction) {
        return new EntityCockatriceEgg(IafEntityRegistry.COCKATRICE_EGG.get(), position.x(), position.y(), position.z(), level);
    }

    /** Aimed a bit higher, as dispensers shot it before 1.20.5 */
    @Override
    public void shoot(Projectile projectile, double x, double y, double z, float power, float uncertainty) {
        projectile.shoot(x, y + 0.1F, z, power, uncertainty);
    }
}
