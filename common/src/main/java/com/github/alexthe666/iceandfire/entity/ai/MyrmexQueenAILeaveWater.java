package com.github.alexthe666.iceandfire.entity.ai;

import com.github.alexthe666.iceandfire.entity.EntityMyrmexQueen;
import com.github.alexthe666.iceandfire.entity.util.MyrmexHive;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * A queen in water inside her hive walks to a dry place of it. Water from above (a water entrance, #5197) lifted her up
 * to the surface, from where she did not come back.
 */
public class MyrmexQueenAILeaveWater extends Goal {
    private static final int SEARCH_TICKS = 60;
    private static final double PUSH = 0.03D;
    private final EntityMyrmexQueen queen;
    private final double speed;
    private int nextSearch;
    private BlockPos dry;

    public MyrmexQueenAILeaveWater(EntityMyrmexQueen queen, double speed) {
        this.queen = queen;
        this.speed = speed;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.queen.isInWater() && this.queen.getHive() != null && this.queen.canMove() && this.queen.isInHive();
    }

    @Override
    public void start() {
        this.dry = null;
        this.queen.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (this.dry == null || this.queen.tickCount >= this.nextSearch) {
            this.nextSearch = this.queen.tickCount + SEARCH_TICKS;
            this.dry = findDryPlace();
        }
        if (this.dry != null) {
            // straight there: a path from under a shaft of water leads up through the water
            this.queen.getMoveControl().setWantedPosition(this.dry.getX() + 0.5D, this.queen.getY(), this.dry.getZ() + 0.5D, this.speed);
            // a walking mob hardly moves in water: 0.02 blocks per tick at her speed
            Vec3 push = new Vec3(this.dry.getX() + 0.5D - this.queen.getX(), 0, this.dry.getZ() + 0.5D - this.queen.getZ()).normalize().scale(PUSH);
            this.queen.setDeltaMovement(this.queen.getDeltaMovement().add(push));
        }
    }

    /** A dry place around the middle of the hive, out of eight tries: a few block reads, only while in water. */
    private BlockPos findDryPlace() {
        MyrmexHive hive = this.queen.getHive();
        Level level = this.queen.level();
        for (int i = 0; i < 8; i++) {
            double angle = this.queen.getRandom().nextDouble() * Math.PI * 2;
            double radius = 3 + this.queen.getRandom().nextInt(6);
            BlockPos pos = hive.getCenter().offset((int) (Math.cos(angle) * radius), 0, (int) (Math.sin(angle) * radius));
            if (!level.isEmptyBlock(pos)) {
                continue;
            }
            pos = this.queen.groundedPos(pos);
            if (level.isEmptyBlock(pos) && level.getFluidState(pos.below()).isEmpty()) {
                return pos;
            }
        }
        return null;
    }
}
