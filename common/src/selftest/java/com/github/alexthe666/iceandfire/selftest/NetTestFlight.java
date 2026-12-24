package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.IceAndFire;
import com.github.alexthe666.iceandfire.client.IafKeybindRegistry;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * IAF_NETTEST=flight (CurseForge report 2026-12-24: "it won't take off", "i can't bring it up or down"): flies a fire, an
 * ice and a lightning dragon as a player does, with key presses only. Each dragon is mounted by a right click twice: on
 * the ground (hold space to take off) and while it flies on its own. Then up, forward with a turn, down, and off with
 * shift. The height is measured on the server. IAF_FLIGHT_AGE=<days> sets the dragons' age (75).
 */
final class NetTestFlight {
    static final boolean ACTIVE = "flight".equals(System.getenv("IAF_NETTEST"));
    private static final int AGE = Integer.parseInt(System.getenv().getOrDefault("IAF_FLIGHT_AGE", "75"));
    private static final int RUNS = 6;
    /** Ticks after the mount: space, forward with a turn, forward, X, shift */
    private static final int UP_END = 60;
    private static final int FORWARD_END = 100;
    private static final int DOWN_START = 105;
    private static final int DOWN_END = 135;
    private static final int OFF = 145;
    private static final int ROOF_BLOCKS = 21 * 21 * 2;

    private static ServerPlayer player;
    private static int ticks = -1;
    private static int run = -1;
    private static int runTicks;
    private static int ridden = -1;
    private static int fails;
    private static boolean done;
    private static EntityDragonBase dragon;
    private static BlockPos pad;
    private static Vec3 mountPos;
    private static Vec3 forwardStart;
    private static float forwardYaw;
    private static double downStart;
    private static int flyingTicks;
    /** The bottom of the dirt and leaves over a dragon that starts from the ground */
    private static int roof;

    private NetTestFlight() {
    }

    private static void check(String name, boolean ok, Object detail) {
        if (!ok) {
            fails++;
        }
        IceAndFire.LOGGER.info("[nettest] CHECK {} {}: {} ({})", ok ? "OK" : "FAIL", runName(), name, detail);
    }

    private static String runName() {
        return new String[]{"fire", "ice", "lightning"}[Math.max(run, 0) / 2 % 3] + (run % 2 == 0 ? " from the ground" : " in the air");
    }

    static void onLogin(ServerPlayer joined) {
        player = joined;
        ticks = 0;
    }

    static void onLogout(net.minecraft.world.entity.player.Player left) {
        if (left != player) {
            return;
        }
        if (!done) {
            check("the client stayed until the end", false, "left at tick " + ticks);
        }
        IceAndFire.LOGGER.info("[nettest] server DONE, failed checks: {}", fails);
        if (player.level().getServer().isDedicatedServer()) {
            player.level().getServer().halt(false);
        }
    }

    private static void startRun(ServerLevel level) {
        if (dragon != null) {
            dragon.discard();
        }
        run++;
        runTicks = 0;
        ridden = -1;
        flyingTicks = 0;
        if (run >= RUNS) {
            done = true;
            IceAndFire.LOGGER.info("[nettest] flight runs done, failed checks: {}", fails);
            player.connection.disconnect(net.minecraft.network.chat.Component.literal("nettest done"));
            return;
        }
        boolean air = run % 2 == 1;
        dragon = (EntityDragonBase) (run / 2 == 0 ? IafEntityRegistry.FIRE_DRAGON : run / 2 == 1 ? IafEntityRegistry.ICE_DRAGON : IafEntityRegistry.LIGHTNING_DRAGON)
            .get().create(level, EntitySpawnReason.COMMAND);
        dragon.snapTo(pad.getX() + 0.5, pad.getY() + (air ? 12 : 0), pad.getZ() + 0.5, 0, 0);
        dragon.finalizeSpawn(level, level.getCurrentDifficultyAt(pad), EntitySpawnReason.COMMAND, null);
        dragon.setAgeInDays(AGE);
        dragon.tame(player);
        dragon.setPersistenceRequired();
        level.addFreshEntity(dragon);
        if (air) {
            dragon.setFlying(true);
        } else if (run == 0) {
            dragon.setCommand(1);
        } else if (run == 2) {
            dragon.setInSittingPose(true);
        } else {
            dragon.setCommand(2);
        }
        reach();
    }

    /** Two layers, dirt and leaves, two blocks above the dragon (a tree or a ledge over its place); counts them when not placing */
    private static int roof(ServerLevel level, boolean place) {
        if (place) {
            roof = (int) Math.ceil(dragon.getBoundingBox().maxY) + 2;
        }
        int left = 0;
        for (BlockPos at : BlockPos.betweenClosed(pad.getX() - 10, roof, pad.getZ() - 10, pad.getX() + 10, roof + 1, pad.getZ() + 10)) {
            if (place) {
                level.setBlock(at, (at.getY() == roof ? Blocks.OAK_LEAVES : Blocks.DIRT).defaultBlockState(), 2);
            } else if (!level.getBlockState(at).isAir()) {
                left++;
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        return left;
    }

    /** In front of the dragon's flank, in reach of a click */
    private static void reach() {
        double side = dragon.getBbWidth() / 2 + 1.5;
        player.connection.teleport(dragon.getX() + side, dragon.getY() + 0.5, dragon.getZ(), 90, 0);
    }

    static void serverTick(MinecraftServer server) {
        if (ticks < 0 || player == null || done) {
            return;
        }
        ticks++;
        ServerLevel level = player.level();
        if (ticks == 40) {
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            pad = new BlockPos(player.getBlockX(), 160, player.getBlockZ());
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int x = -20; x <= 20; x++) {
                for (int z = -20; z <= 20; z++) {
                    level.setBlock(at.set(pad.getX() + x, pad.getY() - 1, pad.getZ() + z), Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
        if (ticks < 60) {
            return;
        }
        if (run < 0) {
            startRun(level);
            return;
        }
        runTicks++;
        if (ridden < 0) {
            // the broken roof drops leaves' loot and dirt: a click with an item in the hand does not mount
            player.getInventory().clearContent();
            if (player.getVehicle() == dragon) {
                ridden = 0;
                mountPos = dragon.position();
                if (run % 2 == 0) {
                    roof(level, true);
                }
                IceAndFire.LOGGER.info("[nettest] {}: mounted by a click after {} ticks, flying {} hovering {}", runName(), runTicks, dragon.isFlying(), dragon.isHovering());
            } else if (runTicks == 160) {
                check("a right click mounts it", false, "player at " + player.position() + ", dragon at " + dragon.position() + " command " + dragon.getCommand());
                startRun(level);
            } else if (runTicks % 10 == 0) {
                if (run % 2 == 1) {
                    dragon.setFlying(true);
                }
                reach();
            }
            return;
        }
        ridden++;
        if (ridden % 20 == 0) {
            IceAndFire.LOGGER.info("[nettest] {} tick {}: y {} control {} flying {} hovering {} controlled {} riding {}", runName(), ridden, String.format("%.1f", dragon.getY() - mountPos.y),
                dragon.getControlState(), dragon.isFlying(), dragon.isHovering(), dragon.getControllingPassenger() == player, player.getVehicle() == dragon);
        }
        if (ridden == UP_END) {
            check("space brings it up", dragon.getY() - mountPos.y > 3, String.format("%.1f blocks in %d ticks", dragon.getY() - mountPos.y, UP_END));
            if (run % 2 == 0) {
                int left = roof(level, false);
                check("breaks the leaves and dirt over it while ridden", left < ROOF_BLOCKS - 40, left + " of " + ROOF_BLOCKS + " blocks left");
            }
            forwardStart = dragon.position();
            forwardYaw = dragon.getYRot();
        }
        if (ridden > UP_END + 5 && ridden <= FORWARD_END && dragon.isFlying() && !dragon.isHovering()) {
            flyingTicks++;
        }
        if (ridden == FORWARD_END) {
            Vec3 way = dragon.position().subtract(forwardStart);
            check("W flies it forward", way.horizontalDistance() > 5, String.format("%.1f blocks", way.horizontalDistance()));
            check("the mouse turns it", Math.abs(net.minecraft.util.Mth.wrapDegrees(dragon.getYRot() - forwardYaw)) > 45, String.format("%.0f degrees", net.minecraft.util.Mth.wrapDegrees(dragon.getYRot() - forwardYaw)));
            check("the server sees forward flight, not hovering", flyingTicks > 25, flyingTicks + " of 35 ticks");
        }
        if (ridden == DOWN_START) {
            downStart = dragon.getY();
        }
        if (ridden == DOWN_END) {
            check("X brings it down", downStart - dragon.getY() > 3, String.format("%.1f blocks in %d ticks", downStart - dragon.getY(), DOWN_END - DOWN_START));
        }
        if (ridden > OFF && (player.getVehicle() == null || ridden == OFF + 60)) {
            check("shift gets off", player.getVehicle() == null, "at tick " + ridden + ", shift " + player.isShiftKeyDown() + ", control " + dragon.getControlState());
            startRun(level);
        }
    }

    /** Client side: the dedicated server must not load it (Minecraft in the signatures). */
    static final class Client {
        private static int ticks;
        private static int ridden = -1;
        private static boolean joined;
        private static boolean finished;
        private static int onFoot;

        private Client() {
        }

        /** As the keyboard does it: by the key, so another mapping on the same key can take it */
        private static void key(KeyMapping mapping, boolean down) {
            KeyMapping.set(InputConstants.getKey(mapping.saveString()), down);
        }

        static boolean offline(Minecraft mc) {
            if (!joined || finished) {
                return false;
            }
            finished = true;
            IceAndFire.LOGGER.info("[nettest] client DONE");
            mc.stop();
            return true;
        }

        static void tick(Minecraft mc) {
            joined = true;
            ticks++;
            if (!(mc.player.getVehicle() instanceof EntityDragonBase dragon)) {
                ridden = -1;
                onFoot++;
                // a screen (the window lost its focus, a click with shift) takes the clicks: the rider never got on again
                if (mc.gui.screen() != null) {
                    IceAndFire.LOGGER.warn("[nettest] closing the screen {}", mc.gui.screen().getClass().getName());
                    mc.gui.setScreen(null);
                }
                for (KeyMapping mapping : new KeyMapping[]{mc.options.keyJump, mc.options.keyUp, mc.options.keyShift, IafKeybindRegistry.dragon_down}) {
                    key(mapping, false);
                }
                if (ticks % 10 == 5) {
                    for (var entity : mc.level.entitiesForRendering()) {
                        if (entity instanceof EntityDragonBase near && near.isAlive() && mc.player.distanceTo(near) < 12) {
                            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, near.getBoundingBox().getCenter());
                        }
                    }
                }
                // shift is up on the server too by then: with shift a click opens the dragon's inventory
                if (ticks % 10 == 7 && onFoot > 10) {
                    KeyMapping.click(InputConstants.getKey(mc.options.keyUse.saveString()));
                }
                return;
            }
            ridden++;
            onFoot = 0;
            key(mc.options.keyJump, ridden < UP_END);
            key(mc.options.keyUp, ridden >= UP_END && ridden < DOWN_END);
            if (ridden >= UP_END && ridden < FORWARD_END) {
                mc.player.setYRot(mc.player.getYRot() + 3);
            }
            key(IafKeybindRegistry.dragon_down, ridden >= DOWN_START && ridden < DOWN_END);
            key(mc.options.keyShift, ridden >= OFF);
            if (ridden % 20 == 10) {
                IceAndFire.LOGGER.info("[nettest] client tick {}: control {} flying {} hovering {} controlled {} motion {}", ridden, dragon.getControlState(), dragon.isFlying(), dragon.isHovering(),
                    dragon.getControllingPassenger() == mc.player, dragon.getDeltaMovement());
            }
        }
    }
}
