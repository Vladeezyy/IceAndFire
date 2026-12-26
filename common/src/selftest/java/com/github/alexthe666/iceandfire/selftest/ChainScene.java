package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.IafConfig;
import com.github.alexthe666.iceandfire.entity.EntityChainTie;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** SCENE_ONLY=chains: chains on dragons and other mobs close up, the click at the ground, and what the chains cost. */
class ChainScene {
    private static final List<Integer> FPS = new ArrayList<>();
    private static final List<Double> MSPT = new ArrayList<>();
    private static Entity pig;
    private static BlockPos clicked;
    /** The chains of the cost scene on the server */
    private static volatile int made;

    static int steps(int t0) {
        DevScene.at(t0, mc -> DevScene.server(mc, p -> {
            dragons(p);
            others(p);
        }));
        DevScene.at(t0 + 1, mc -> DevScene.check("realistic chains are off by default", !IafConfig.realisticChains, IafConfig.realisticChains));
        view(t0 + 45, "chains_off", new BlockPos(0, 6, 40), new BlockPos(0, 1, 20));
        DevScene.at(t0 + 56, mc -> IafConfig.realisticChains = true);
        view(t0 + 60, "chains_front", new BlockPos(0, 6, 40), new BlockPos(0, 1, 20));
        view(t0 + 75, "chains_side", new BlockPos(-26, 6, 32), new BlockPos(-14, 1, 20));
        view(t0 + 90, "chains_above", new BlockPos(0, 12, 31), new BlockPos(0, 0, 20));
        view(t0 + 105, "chains_anchor", new BlockPos(-7, 2, 26), new BlockPos(-9, 0, 22));
        view(t0 + 120, "chains_others", new BlockPos(0, 3, 8), new BlockPos(0, 1, 0));
        DevScene.at(t0 + 130, mc -> DevScene.server(mc, p -> level(p).getEntitiesOfClass(EntityDragonBase.class, box()).forEach(dragon -> {
            dragon.setInSittingPose(true);
            dragon.setOrderedToSit(true);
        })));
        view(t0 + 200, "chains_sitting", new BlockPos(-26, 6, 32), new BlockPos(-14, 1, 20));
        DevScene.at(t0 + 210, mc -> DevScene.server(mc, ChainScene::clickSetup));
        DevScene.at(t0 + 235, ChainScene::click);
        DevScene.at(t0 + 255, mc -> DevScene.server(mc, ChainScene::clickCheck));
        return cost(t0 + 270);
    }

    private static ServerLevel level(ServerPlayer player) {
        return (ServerLevel) player.level();
    }

    private static AABB box() {
        return new AABB(DevScene.stage).inflate(64, 30, 64);
    }

    private static void clear(ServerPlayer player) {
        level(player).getEntities((Entity) null, box(), e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
    }

    private static void view(int t, String name, BlockPos eye, BlockPos target) {
        DevScene.at(t, mc -> DevScene.server(mc, p -> {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            DevScene.look(p, DevScene.stage.offset(eye), DevScene.stage.offset(target));
        }));
        DevScene.at(t + 9, mc -> DevScene.shot(mc, name));
    }

    private static void anchor(ServerLevel level, Entity mob, BlockPos at) {
        EntityChainTie tie = EntityChainTie.getKnotForPosition(level, at);
        ChainTest.chains(mob).attachChain(tie != null ? tie : EntityChainTie.createAnchor(level, at));
    }

    /** Three dragons of three ages seen from the side, two anchors each: one near the neck, one behind. */
    private static void dragons(ServerPlayer player) {
        List<EntityType<?>> kinds = List.of(IafEntityRegistry.FIRE_DRAGON.get(), IafEntityRegistry.ICE_DRAGON.get(), IafEntityRegistry.LIGHTNING_DRAGON.get());
        int[] ages = {60, 45, 30};
        for (int i = 0; i < 3; i++) {
            BlockPos at = DevScene.stage.offset(i * 14 - 14, 0, 20);
            EntityDragonBase dragon = (EntityDragonBase) DevScene.place(level(player), kinds.get(i), at, 60);
            dragon.setAgeInDays(ages[i]);
            anchor(level(player), dragon, at.offset(-2, 0, 5));
            anchor(level(player), dragon, at.offset(5, 0, 3));
        }
    }

    /** A pig on the ground, one on a wall, one on the other pig, close to and far from the end. */
    private static void others(ServerPlayer player) {
        ServerLevel level = level(player);
        Entity near = DevScene.place(level, net.minecraft.world.entity.EntityTypes.PIG, DevScene.stage.offset(-6, 0, 0), 0);
        anchor(level, near, DevScene.stage.offset(-4, 0, 0));
        BlockPos wall = DevScene.stage.offset(6, 0, 0);
        level.setBlock(wall, Blocks.COBBLESTONE_WALL.defaultBlockState(), 3);
        Entity far = DevScene.place(level, net.minecraft.world.entity.EntityTypes.PIG, DevScene.stage.offset(0, 0, 0), 0);
        ChainTest.chains(far).attachChain(EntityChainTie.createTie(level, wall));
        Entity pair = DevScene.place(level, net.minecraft.world.entity.EntityTypes.PIG, DevScene.stage.offset(2, 0, 3), 0);
        ChainTest.chains(pair).attachChain(far);
    }

    /** A pig the player leads, an empty hand and a torch in the other. */
    private static void clickSetup(ServerPlayer player) {
        clear(player);
        DevScene.look(player, DevScene.stage.offset(0, 2, 5), DevScene.stage.offset(0, 0, 3));
        clicked = DevScene.stage.offset(0, -1, 3);
        pig = DevScene.place(level(player), net.minecraft.world.entity.EntityTypes.PIG, DevScene.stage.offset(-3, 0, 3), 0);
        ChainTest.chains(pig).attachChain(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH, 8));
    }

    /** As Minecraft#startUseItem: the off hand gets the click only if the main hand had no use for it. */
    private static void click(Minecraft mc) {
        BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(clicked.above()), Direction.UP, clicked, false);
        for (InteractionHand hand : InteractionHand.values()) {
            if (mc.gameMode.useItemOn(mc.player, hand, hit).consumesAction()) {
                break;
            }
        }
    }

    private static void clickCheck(ServerPlayer player) {
        List<Entity> ends = ChainTest.chains(pig).getChainedTo();
        boolean free = level(player).getBlockState(clicked.above()).isAir();
        DevScene.check("a click at the ground anchors the led mob and leaves the torch", ends.size() == 1 && ends.get(0) instanceof EntityChainTie tie && tie.isAnchor() && free,
            ends + ", block above " + level(player).getBlockState(clicked.above()));
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        clear(player);
    }

    /** 30 still dragons in view without chains and with three on each, three rounds; the first seconds of each settle. */
    private static int cost(int t0) {
        DevScene.at(t0, mc -> {
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
            // 30 fps after a minute without input otherwise
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            DevScene.server(mc, p -> {
                DevScene.look(p, DevScene.stage.offset(0, 22, 44), DevScene.stage.offset(0, 0, 15));
                for (int i = 0; i < 30; i++) {
                    BlockPos at = at(i);
                    ((EntityDragonBase) DevScene.place(level(p), i % 3 == 0 ? IafEntityRegistry.FIRE_DRAGON.get() : i % 3 == 1 ? IafEntityRegistry.ICE_DRAGON.get() : IafEntityRegistry.LIGHTNING_DRAGON.get(), at, 180)).setAgeInDays(80);
                }
            });
        });
        int t = t0 + 160;
        for (int round = 1; round <= 3; round++) {
            for (boolean chained : new boolean[]{false, true}) {
                DevScene.at(t, mc -> DevScene.server(mc, p -> {
                    level(p).getEntitiesOfClass(EntityChainTie.class, box()).forEach(tie -> tie.remove(Entity.RemovalReason.DISCARDED));
                    level(p).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box()).forEach(Entity::discard);
                    made = 0;
                    if (chained) {
                        for (EntityDragonBase dragon : level(p).getEntitiesOfClass(EntityDragonBase.class, box())) {
                            BlockPos at = dragon.blockPosition();
                            anchor(level(p), dragon, at.offset(5, 0, 2));
                            anchor(level(p), dragon, at.offset(-5, 0, 2));
                            anchor(level(p), dragon, at.offset(4, 0, -4));
                            made += ChainTest.chains(dragon).getChainedTo().size();
                        }
                    }
                }));
                for (int s = 60; s <= 160; s += 20) {
                    DevScene.at(t + s, mc -> {
                        FPS.add(mc.getFps());
                        MSPT.add(mc.getSingleplayerServer().getAverageTickTimeNanos() / 1.0E6);
                    });
                }
                String name = "round " + round + (chained ? ", 90 chains" : ", no chains");
                DevScene.at(t + 161, mc -> {
                    int shown = 0;
                    for (Entity e : mc.level.entitiesForRendering()) {
                        if (e instanceof EntityDragonBase) {
                            shown += ChainTest.chains(e).getChainedTo().size();
                        }
                    }
                    StringBuilder missing = new StringBuilder();
                    if (chained) {
                        for (Entity e : mc.level.entitiesForRendering()) {
                            if (e instanceof EntityDragonBase && ChainTest.chains(e).getChainedTo().size() < 3) {
                                Entity there = level(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0)).getEntity(e.getId());
                                missing.append(", ").append(e.position()).append(" has ").append(ChainTest.chains(e).getChainedTo()).append(", on the server ").append(there == null ? null : ChainTest.chains(there).getChainedTo());
                            }
                        }
                    }
                    double fps = FPS.stream().mapToInt(Integer::intValue).average().orElse(0);
                    DevScene.check("cost " + name, shown == made && (made > 80) == chained, String.format("%d of %d on the client, %.0f fps, %.2f ms per frame, %.2f ms per tick%s", shown, made, fps, 1000 / fps,
                        MSPT.stream().mapToDouble(Double::doubleValue).average().orElse(0), missing));
                    FPS.clear();
                    MSPT.clear();
                });
                if (round == 1) {
                    DevScene.at(t + 159, mc -> DevScene.shot(mc, chained ? "cost_chains" : "cost_none"));
                }
                t += 170;
            }
        }
        return t;
    }

    private static BlockPos at(int i) {
        return DevScene.stage.offset(i % 6 * 14 - 35, 0, 25 - i / 6 * 12);
    }
}
