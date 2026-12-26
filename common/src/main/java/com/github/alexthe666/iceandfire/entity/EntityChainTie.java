package com.github.alexthe666.iceandfire.entity;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import com.github.alexthe666.iceandfire.entity.props.EntityDataProvider;
import com.github.alexthe666.iceandfire.item.IafItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** The end of a chain: a knot around a wall block, or an anchor on the ground (in the free block above it). */
public class EntityChainTie extends BlockAttachedEntity {

    private static final EntityDataAccessor<Boolean> ON_GROUND_BLOCK = SynchedEntityData.defineId(EntityChainTie.class, EntityDataSerializers.BOOLEAN);

    public EntityChainTie(EntityType<? extends BlockAttachedEntity> type, Level worldIn) {
        super(type, worldIn);
    }

    public EntityChainTie(EntityType<? extends BlockAttachedEntity> type, Level worldIn, BlockPos hangingPositionIn) {
        super(type, worldIn, hangingPositionIn);
        this.setPos(hangingPositionIn.getX() + 0.5D, hangingPositionIn.getY(), hangingPositionIn.getZ() + 0.5D);
    }

    public static EntityChainTie createTie(Level worldIn, BlockPos fence) {
        EntityChainTie entityChainTie = new EntityChainTie(IafEntityRegistry.CHAIN_TIE.get(), worldIn, fence);
        worldIn.addFreshEntity(entityChainTie);
        entityChainTie.playPlacementSound();
        return entityChainTie;
    }

    /** @param pos the free block above the ground */
    public static EntityChainTie createAnchor(Level worldIn, BlockPos pos) {
        EntityChainTie anchor = new EntityChainTie(IafEntityRegistry.CHAIN_TIE.get(), worldIn, pos);
        anchor.setAnchor(true);
        worldIn.addFreshEntity(anchor);
        anchor.playPlacementSound();
        return anchor;
    }

    /** @param pos the block the anchor would stand in: nothing solid in it, a full top face below it */
    public static boolean canAnchorAt(Level worldIn, BlockPos pos) {
        BlockState state = worldIn.getBlockState(pos);
        return state.getCollisionShape(worldIn, pos).isEmpty() && state.getFluidState().isEmpty()
            && worldIn.getBlockState(pos.below()).isFaceSturdy(worldIn, pos.below(), Direction.UP);
    }

    public boolean isAnchor() {
        return this.entityData.get(ON_GROUND_BLOCK);
    }

    private void setAnchor(boolean anchor) {
        this.entityData.set(ON_GROUND_BLOCK, anchor);
        this.recalculateBoundingBox();
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ON_GROUND_BLOCK.equals(key) && this.pos != null) {
            this.recalculateBoundingBox();
        }
    }

    /** Where the chain ends, above the entity's position (the middle of its block) */
    public double getChainHeight() {
        return this.isAnchor() ? -0.2D : 0.45D;
    }

    @Nullable
    public static EntityChainTie getKnotForPosition(Level worldIn, BlockPos pos) {
        int i = pos.getX();
        int j = pos.getY();
        int k = pos.getZ();

        for (EntityChainTie entityleashknot : worldIn.getEntitiesOfClass(EntityChainTie.class,
            new AABB(i - 1.0D, j - 1.0D, k - 1.0D, i + 1.0D, j + 1.0D, k + 1.0D))) {
            if (entityleashknot != null && entityleashknot.getPos() != null && entityleashknot.getPos().equals(pos)) {
                return entityleashknot;
            }
        }
        return null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {
        builder.define(ON_GROUND_BLOCK, false);
    }

    @Override
    public void setPos(double x, double y, double z) {
        super.setPos(Mth.floor(x) + 0.5D, Mth.floor(y) + 0.5D, Mth.floor(z) + 0.5D);
    }

    @Override
    protected void recalculateBoundingBox() {
        this.setPosRaw(this.pos.getX() + 0.5D, this.pos.getY() + 0.5D,
            this.pos.getZ() + 0.5D);
        double xSize = 0.3D;
        double ySize = this.isAnchor() ? 0.45D : 0.875D;
        double zSize = xSize;
        this.setBoundingBox(new AABB(this.getX() - xSize, this.getY() - 0.5, this.getZ() - zSize,
            this.getX() + xSize, this.getY() + ySize - 0.5, this.getZ() + zSize));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() != null && source.getEntity() instanceof Player) {
            return super.hurtServer(level, source, amount);
        }
        return false;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput compound) {
        BlockPos blockpos = this.getPos();
        compound.putInt("TileX", blockpos.getX());
        compound.putInt("TileY", blockpos.getY());
        compound.putInt("TileZ", blockpos.getZ());
        compound.putBoolean("Anchor", this.isAnchor());
    }

    @Override
    public void readAdditionalSaveData(ValueInput compound) {
        this.pos = new BlockPos(compound.getIntOr("TileX", 0), compound.getIntOr("TileY", 0), compound.getIntOr("TileZ", 0));
        this.setAnchor(compound.getBooleanOr("Anchor", false));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 1024.0D;
    }

    @Override
    public void dropItem(net.minecraft.server.level.ServerLevel level, @Nullable Entity brokenEntity) {
        this.playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.0F, 1.0F);
    }

    @Override
    public void remove(Entity.@NotNull RemovalReason removalReason) {
        super.remove(removalReason);
        double d0 = 30D;

        List<LivingEntity> list = this.level().getEntitiesOfClass(LivingEntity.class, new AABB(this.getX() - d0, this.getY() - d0, this.getZ() - d0, this.getX() + d0, this.getY() + d0, this.getZ() + d0));

        for (LivingEntity livingEntity : list) {
            EntityDataProvider.getExisting(livingEntity).ifPresent(data -> {
                if (data.chainData.isChainedTo(this)) {
                    data.chainData.removeChain(this);
                    ItemEntity entityitem = new ItemEntity(this.level(), this.getX(), this.getY() + 1, this.getZ(), new ItemStack(IafItemRegistry.CHAIN.get()));
                    entityitem.setDefaultPickUpDelay();
                    this.level().addFreshEntity(entityitem);
                }
            });
        }
    }

    @Override
    public @NotNull InteractionResult interact(@NotNull Player player, @NotNull InteractionHand hand) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        } else {
            AtomicBoolean flag = new AtomicBoolean(false);
            double radius = 30D;
            List<LivingEntity> list = this.level().getEntitiesOfClass(LivingEntity.class, new AABB(this.getX() - radius, this.getY() - radius, this.getZ() - radius, this.getX() + radius, this.getY() + radius, this.getZ() + radius));

            for (LivingEntity livingEntity : list) {
                EntityDataProvider.getExisting(livingEntity).ifPresent(data -> {
                    if (data.chainData.isChainedTo(player)) {
                        data.chainData.removeChain(player);
                        data.chainData.attachChain(this);
                        flag.set(true);
                    }
                });
            }

            if (!flag.get()) {
                this.remove(RemovalReason.DISCARDED);
                return InteractionResult.SUCCESS;
            }

            return InteractionResult.CONSUME;
        }
    }



    @Override
    public boolean survives() {
        if (this.isAnchor()) {
            BlockPos below = this.pos.below();
            return this.level().getBlockState(below).isFaceSturdy(this.level(), below, Direction.UP)
                && !this.level().getBlockState(this.pos).isCollisionShapeFullBlock(this.level(), this.pos);
        }
        return this.level().getBlockState(this.pos).getBlock() instanceof WallBlock;
    }

    
    public void playPlacementSound() {
        this.playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.0F, 1.0F);
    }
}
