package com.github.alexthe666.iceandfire.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class EntityDragonPart extends EntityMutlipartPart {
    private EntityDragonBase dragon;

    public EntityDragonPart(EntityType<?> t, Level world) {
        super(t, world);
    }

    public EntityDragonPart(EntityType<?> type, EntityDragonBase dragon, float radius, float angleYaw, float offsetY,
        float sizeX, float sizeY, float damageMultiplier) {
        super(type, dragon, radius, angleYaw, offsetY, sizeX, sizeY, damageMultiplier);
        this.dragon = dragon;
    }

    public EntityDragonPart(EntityDragonBase parent, float radius, float angleYaw, float offsetY, float sizeX, float sizeY, float damageMultiplier) {
        super(IafEntityRegistry.DRAGON_MULTIPART.get(), parent, radius, angleYaw, offsetY, sizeX, sizeY,
            damageMultiplier);
        this.dragon = parent;
    }

    @Override
    public void tick() {
        super.tick();
        // the head of a lying dragon turns without its body
        if (this.dragon != null && this.dragon.headPart == this && this.dragon.isLyingDown() && !this.level().isClientSide() && this.tickCount > 10) {
            Vec3 mouth = this.dragon.getHeadPosition();
            this.setPos(mouth.x, mouth.y - this.getBbHeight() * 0.5, mouth.z);
        }
    }

    @Override
    protected float getOffsetY() {
        return this.dragon != null && this.dragon.isLyingDown() ? 0 : super.getOffsetY();
    }

    @Override
    public void collideWithNearbyEntities() {
    }
}
