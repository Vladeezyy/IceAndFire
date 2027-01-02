package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.IafConfig;
import com.github.alexthe666.iceandfire.entity.EntityChainTie;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Tied dragons that lie down (IafConfig.tiedDragonsLieDown): all three kinds, and a free fire dragon that does not. */
class LyingTest {
    private static final int FLOOR = 200;
    private static final String[] KINDS = {"fire", "ice", "lightning", "free fire"};
    private static final List<Case> CASES = new ArrayList<>();
    private static int waited;

    /** One dragon at the middle of its own chunk looking west, its target in front of it. */
    private static final class Case {
        final String name;
        final BlockPos middle;
        EntityDragonBase dragon;
        LivingEntity target;
        EntityChainTie anchor;
        Vec3 lay;
        float layYaw;
        double moved;
        double turned;
        int breath;
        int breathBehind;
        int ticksFront;
        int noTarget;
        int otherTarget;
        int bites;
        int otherAttacks;
        int flew;
        double mouthLow = 1000;
        double mouthHigh = -1000;
        double mouthNear = 1000;
        float healthFront;

        Case(String name, BlockPos middle) {
            this.name = name;
            this.middle = middle;
        }

        boolean tied() {
            return this.anchor != null;
        }

        void discardAll() {
            this.dragon.discard();
            this.target.discard();
        }
    }

    private static ChunkPos chunk(int i) {
        return new ChunkPos(530, 500 + i * 4);
    }

    static boolean hold(int tick, ServerLevel level) {
        if (tick != 860 || waited++ >= 200) {
            return false;
        }
        for (int i = 0; i < KINDS.length; i++) {
            BlockPos middle = chunk(i).getMiddleBlockPosition(FLOOR + 1);
            if (!level.isPositionEntityTicking(middle) || !level.isPositionEntityTicking(middle.west(16))) {
                return true;
            }
        }
        return false;
    }

    static void onTick(int tick, ServerLevel level) {
        if (tick == 820) {
            SelfTest.check("tied dragons lie down only with the option on", !IafConfig.tiedDragonsLieDown, "on " + IafConfig.tiedDragonsLieDown);
            force(level, true);
        } else if (tick == 860) {
            start(level);
        } else if (tick > 860 && tick < 920 && tick != 890) {
            // until it lies it looks around and may turn, also in the tick it lies down: lying it reaches only what is in front of it,
            // and the targets are in the west
            CASES.stream().filter(Case::tied).forEach(LyingTest::faceWest);
        } else if (tick == 890) {
            for (Case c : CASES) {
                SelfTest.check(c.name + " dragon stands with the option off", !c.dragon.isLyingDown() && c.dragon.lieProgress == 0 && c.dragon.onGround(), "lying " + c.dragon.isLyingDown() + ", on ground " + c.dragon.onGround());
            }
            IafConfig.tiedDragonsLieDown = true;
        } else if (tick == 920) {
            for (Case c : CASES) {
                SelfTest.check(c.name + " dragon " + (c.tied() ? "lies down" : "stays up"), c.dragon.isLyingDown() == c.tied() && c.dragon.lieProgress == (c.tied() ? 20 : 0), "lying " + c.dragon.isLyingDown() + ", progress " + c.dragon.lieProgress);
                c.lay = c.dragon.position();
                c.layYaw = c.dragon.yBodyRot;
                c.healthFront = c.target.getHealth();
            }
            CASES.remove(3).discardAll();
        } else if (tick > 920 && tick <= 1080) {
            CASES.forEach(c -> front(c, tick));
        } else if (tick == 1081) {
            CASES.forEach(LyingTest::frontCheck);
        } else if (tick > 1120 && tick <= 1160) {
            CASES.forEach(c -> {
                c.dragon.setTarget(c.target);
                c.breathBehind += c.dragon.isBreathingFire() ? 1 : 0;
                watch(c);
            });
        } else if (tick == 1161) {
            CASES.forEach(LyingTest::nearStart);
        } else if (tick > 1161 && tick <= 1260) {
            CASES.forEach(LyingTest::near);
        } else if (tick == 1261) {
            CASES.forEach(LyingTest::nearCheck);
        } else if (tick == 1330) {
            for (Case c : CASES) {
                SelfTest.check(c.name + " dragon gets up when freed", !c.dragon.isLyingDown() && c.dragon.lieProgress == 0, "lying " + c.dragon.isLyingDown() + ", progress " + c.dragon.lieProgress);
                c.discardAll();
            }
            CASES.clear();
            IafConfig.tiedDragonsLieDown = false;
            force(level, false);
        }
    }

    private static void force(ServerLevel level, boolean load) {
        for (int i = 0; i < KINDS.length; i++) {
            level.setChunkForced(chunk(i).x(), chunk(i).z(), load);
            // the target's, or it takes one hit only: its time without damage does not run out
            level.setChunkForced(chunk(i).x() - 1, chunk(i).z(), load);
        }
    }

    private static void start(ServerLevel level) {
        List<EntityType<? extends EntityDragonBase>> types = List.of(IafEntityRegistry.FIRE_DRAGON.get(), IafEntityRegistry.ICE_DRAGON.get(), IafEntityRegistry.LIGHTNING_DRAGON.get(), IafEntityRegistry.FIRE_DRAGON.get());
        for (int i = 0; i < KINDS.length; i++) {
            Case c = new Case(KINDS[i], chunk(i).getMiddleBlockPosition(FLOOR + 1));
            for (int x = -24; x <= 24; x++) {
                for (int z = -14; z <= 14; z++) {
                    level.setBlock(c.middle.offset(x, -1, z), Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            c.dragon = types.get(i).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            faceWest(c);
            c.dragon.setAgeInDays(60);
            c.dragon.setPersistenceRequired();
            level.addFreshEntity(c.dragon);
            c.target = ChainTest.target(level, c.middle.offset(-14, 0, 5));
            if (i < 3) {
                c.anchor = EntityChainTie.createAnchor(level, c.middle.east(4));
                ChainTest.chains(c.dragon).attachChain(c.anchor);
            } else {
                c.dragon.setCommand(1);
                c.dragon.setOrderedToSit(true);
            }
            CASES.add(c);
        }
    }

    private static void faceWest(Case c) {
        c.dragon.snapTo(c.middle.getX() + 0.5, c.middle.getY(), c.middle.getZ() + 0.5, 90, 0);
        c.dragon.yBodyRot = 90;
        c.dragon.setYHeadRot(90);
    }

    private static void watch(Case c) {
        c.moved = Math.max(c.moved, c.dragon.position().distanceTo(c.lay));
        c.turned = Math.max(c.turned, Math.abs(net.minecraft.util.Mth.wrapDegrees(c.dragon.yBodyRot - c.layYaw)));
        c.flew += c.dragon.isFlying() || c.dragon.isHovering() ? 1 : 0;
    }

    private static void front(Case c, int tick) {
        // seen failing once in some ten runs with a dragon that never attacked: what of it stood still
        c.ticksFront = c.ticksFront == 0 ? c.dragon.tickCount : c.ticksFront;
        c.noTarget += c.dragon.getTarget() == null ? 1 : 0;
        c.otherTarget += c.dragon.getTarget() != null && c.dragon.getTarget() != c.target ? 1 : 0;
        if (c.dragon.getTarget() == null) {
            c.dragon.setTarget(c.target);
        }
        watch(c);
        if (c.dragon.isActuallyBreathingFire()) {
            c.breath++;
            Vec3 mouth = c.dragon.getHeadPosition();
            c.mouthLow = Math.min(c.mouthLow, mouth.y - c.dragon.getY());
            c.mouthHigh = Math.max(c.mouthHigh, mouth.y - c.dragon.getY());
            c.mouthNear = Math.min(c.mouthNear, mouth.distanceTo(c.dragon.position()));
        }
    }

    private static void frontCheck(Case c) {
        float size = c.dragon.getRenderSize() / 3;
        SelfTest.check(c.name + " dragon lies where it is", c.moved < 0.3 && c.turned < 1 && c.flew == 0, String.format("moved %.2f, turned %.1f, flew %d", c.moved, c.turned, c.flew));
        SelfTest.check(c.name + " dragon breathes at what is in front of it", c.breath > 20 && c.target.getHealth() < c.healthFront - 15, c.breath + " ticks, health " + c.healthFront + " to " + c.target.getHealth()
                + (c.breath > 20 ? "" : ", sleeping " + c.dragon.isSleeping() + ", target " + c.dragon.getTarget() + ", in front " + c.dragon.isInFrontOfLying(c.target) + ", attack " + c.dragon.groundAttack
                + ", breathing " + c.dragon.isBreathingFire() + ", sees it " + c.dragon.hasLineOfSight(c.target) + ", animation tick " + c.dragon.getAnimationTick()
                + ", ticked " + (c.dragon.tickCount - c.ticksFront) + ", without a target " + c.noTarget + ", at another " + c.otherTarget));
        SelfTest.check(c.name + " dragon breathes from the ground", c.mouthLow > 0 && c.mouthHigh < 0.35 * size && c.mouthNear > 1.6 * size, String.format("mouth %.2f to %.2f high, %.2f away, size %.2f", c.mouthLow, c.mouthHigh, c.mouthNear, size));
        c.target.setPos(c.middle.getX() + 14.5, c.middle.getY(), c.middle.getZ() + 0.5);
    }

    private static void nearStart(Case c) {
        SelfTest.check(c.name + " dragon does not breathe behind itself", c.breathBehind == 0 && c.moved < 0.3 && c.turned < 1, String.format("%d ticks, moved %.2f, turned %.1f", c.breathBehind, c.moved, c.turned));
        c.target.setPos(c.middle.getX() - 5.5, c.middle.getY(), c.middle.getZ() + 0.5);
        c.target.setHealth(1024);
    }

    private static void near(Case c) {
        c.dragon.setTarget(c.target);
        watch(c);
        c.bites += c.dragon.getAnimation() == EntityDragonBase.ANIMATION_BITE ? 1 : 0;
        c.otherAttacks += c.dragon.getAnimation() == EntityDragonBase.ANIMATION_TAILWHACK || c.dragon.getAnimation() == EntityDragonBase.ANIMATION_WINGBLAST || c.dragon.getAnimation() == EntityDragonBase.ANIMATION_SHAKEPREY ? 1 : 0;
    }

    private static void nearCheck(Case c) {
        SelfTest.check(c.name + " dragon bites what is next to its head", c.bites > 0 && c.otherAttacks == 0 && c.target.getHealth() < 1024 && c.moved < 0.3, String.format("%d ticks of biting, %d of others, health %.0f, moved %.2f", c.bites, c.otherAttacks, c.target.getHealth(), c.moved));
        c.target.discard();
        c.anchor.remove(Entity.RemovalReason.DISCARDED);
    }
}
