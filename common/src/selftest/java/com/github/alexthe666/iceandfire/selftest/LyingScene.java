package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.IafConfig;
import com.github.alexthe666.iceandfire.entity.EntityChainTie;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.vladeezyy.rampart.client.model.AdvancedModelBox;
import dev.vladeezyy.rampart.client.model.TabulaModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** SCENE_ONLY=lying: tied dragons lying and breathing, the mouth of the model against the one of the breath, the cost. */
class LyingScene {
    static final boolean ONLY = "lying".equals(System.getenv("SCENE_ONLY"));
    private static final List<Integer> FPS = new ArrayList<>();
    private static final List<Double> MSPT = new ArrayList<>();
    private static final Map<String, float[]> MOUTHS = new HashMap<>();
    /** By entity id: the turn and lift of the head when last looked at, and since which tick it is still */
    private static final Map<Integer, float[]> HEADS = new HashMap<>();
    private static final List<LivingEntity> TARGETS = new ArrayList<>();
    private static volatile boolean fight;

    static int steps(int t0) {
        DevScene.at(t0, mc -> {
            DevScene.check("tied dragons lie down only with the option on", !IafConfig.tiedDragonsLieDown, IafConfig.tiedDragonsLieDown);
            IafConfig.realisticChains = true;
            DevScene.server(mc, LyingScene::dragons);
        });
        view(t0 + 50, "standing", new BlockPos(0, 9, 42), new BlockPos(0, 1, 20));
        // without AI until then: they would turn away from their targets
        DevScene.at(t0 + 60, mc -> {
            IafConfig.tiedDragonsLieDown = true;
            DevScene.server(mc, p -> level(p).getEntitiesOfClass(EntityDragonBase.class, box()).forEach(dragon -> dragon.setNoAi(false)));
        });
        view(t0 + 71, "going_down", new BlockPos(0, 9, 42), new BlockPos(0, 1, 20));
        view(t0 + 100, "front", new BlockPos(0, 9, 42), new BlockPos(0, 1, 20));
        view(t0 + 115, "above", new BlockPos(0, 26, 24), new BlockPos(0, 0, 20));
        DevScene.at(t0 + 125, mc -> fight = true);
        for (int t = t0 + 125; t < t0 + 420; t += 2) {
            DevScene.at(t, mc -> {
                DevScene.server(mc, LyingScene::fight);
                mouths(mc);
            });
        }
        String[] kinds = {"fire", "ice", "lightning"};
        for (int i = 0; i < 3; i++) {
            int x = i * 22 - 22;
            view(t0 + 170 + i * 60, "breath_side_" + kinds[i], new BlockPos(x + 13, 4, 33), new BlockPos(x, 1, 26));
            view(t0 + 190 + i * 60, "breath_front_" + kinds[i], new BlockPos(x - 6, 4, 38), new BlockPos(x, 1, 24));
        }
        DevScene.at(t0 + 421, mc -> {
            fight = false;
            for (String kind : kinds) {
                float[] far = MOUTHS.getOrDefault(kind, new float[]{0, 99, 99, 0});
                DevScene.check("the breath of the " + kind + " dragon leaves its mouth", far[0] > 20 && far[1] < 0.2F, String.format("%.0f frames, %.2f model blocks apart at most, %.2f above, %.0f degrees turned", far[0], far[1], far[2], far[3]));
            }
        });
        DevScene.at(t0 + 425, mc -> DevScene.server(mc, p -> level(p).getEntitiesOfClass(EntityDragonBase.class, box()).forEach(dragon -> dragon.hurt(level(p).damageSources().genericKill(), 100000))));
        view(t0 + 440, "dying", new BlockPos(0, 9, 42), new BlockPos(0, 1, 20));
        view(t0 + 480, "dead", new BlockPos(0, 9, 42), new BlockPos(0, 1, 20));
        DevScene.at(t0 + 495, mc -> DevScene.server(mc, LyingScene::clear));
        // SCENE_COST=0: without the cost, the longer half
        return "0".equals(System.getenv("SCENE_COST")) ? t0 + 500 : cost(t0 + 500);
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
        DevScene.at(t + 9, mc -> DevScene.shot(mc, "lying_" + name));
    }

    private static EntityDragonBase dragon(ServerPlayer player, EntityType<?> kind, BlockPos at, int age) {
        EntityDragonBase dragon = (EntityDragonBase) DevScene.place(level(player), kind, at, 0);
        dragon.setAgeInDays(age);
        dragon.tame(player);
        for (BlockPos end : List.of(at.offset(6, 0, 1), at.offset(-6, 0, 1), at.offset(3, 0, -7))) {
            ChainTest.chains(dragon).attachChain(EntityChainTie.createAnchor(level(player), end));
        }
        return dragon;
    }

    /** The three kinds looking south, each with a target in front, one straight, one to a side, one to a side and up. */
    private static void dragons(ServerPlayer player) {
        List<EntityType<?>> kinds = List.of(IafEntityRegistry.FIRE_DRAGON.get(), IafEntityRegistry.ICE_DRAGON.get(), IafEntityRegistry.LIGHTNING_DRAGON.get());
        for (int i = 0; i < 3; i++) {
            BlockPos at = DevScene.stage.offset(i * 22 - 22, 0, 18);
            dragon(player, kinds.get(i), at, 60);
            LivingEntity target = (LivingEntity) DevScene.place(level(player), net.minecraft.world.entity.EntityTypes.IRON_GOLEM, at.offset(i * 5, i * 3, 15), 180);
            target.setNoGravity(true);
            target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1024);
            target.setHealth(1024);
            TARGETS.add(target);
        }
    }

    private static void fight(ServerPlayer player) {
        for (EntityDragonBase dragon : level(player).getEntitiesOfClass(EntityDragonBase.class, box())) {
            LivingEntity target = null;
            for (LivingEntity one : TARGETS) {
                target = target == null || one.distanceToSqr(dragon) < target.distanceToSqr(dragon) ? one : target;
            }
            dragon.setTarget(fight ? target : null);
        }
    }

    /** Where the last drawn frame had the mouth, against getHeadPosition, both in blocks of a dragon of the model's size. */
    private static void mouths(Minecraft mc) {
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof EntityDragonBase dragon && dragon.lieProgress >= 20 && dragon.isBreathingFire()
                && mc.getEntityRenderDispatcher().getRenderer(dragon) instanceof LivingEntityRenderer<?, ?, ?> renderer && renderer.getModel() instanceof TabulaModel model) {
                // while the head turns the last drawn frame is some ticks behind on a busy computer
                float[] head = HEADS.computeIfAbsent(dragon.getId(), k -> new float[]{1000, 0, 0});
                if (Math.abs(head[0] - dragon.yHeadRot) > 0.5F || Math.abs(head[1] - dragon.getXRot()) > 0.5F) {
                    head[0] = dragon.yHeadRot;
                    head[1] = dragon.getXRot();
                    head[2] = dragon.tickCount;
                }
                if (dragon.tickCount - head[2] < 6) {
                    continue;
                }
                Vec3 drawn = mouth(model, dragon);
                Vec3 breath = dragon.getHeadPosition();
                float size = dragon.getRenderSize() / 3;
                String kind = dragon.getType() == IafEntityRegistry.FIRE_DRAGON.get() ? "fire" : dragon.getType() == IafEntityRegistry.ICE_DRAGON.get() ? "ice" : "lightning";
                float[] far = MOUTHS.computeIfAbsent(kind, k -> new float[4]);
                far[0]++;
                far[1] = Math.max(far[1], (float) drawn.distanceTo(breath) / size);
                far[2] = Math.max(far[2], (float) (breath.y - drawn.y) / size);
                far[3] = Math.max(far[3], Math.abs(Mth.wrapDegrees(dragon.yHeadRot - dragon.yBodyRot)));
            }
        }
    }

    private static Vec3 mouth(TabulaModel model, EntityDragonBase dragon) {
        List<AdvancedModelBox> chain = new ArrayList<>();
        for (AdvancedModelBox box = model.getCube("Head"); box != null; box = box.getParent()) {
            chain.add(0, box);
        }
        PoseStack pose = new PoseStack();
        chain.forEach(box -> box.translateAndRotate(pose));
        Vector3f at = pose.last().pose().transformPosition(new Vector3f(0, 0.7F / 16, -7.8F / 16));
        // as LivingEntityRenderer: turned, mirrored, moved up
        float size = dragon.getRenderSize() / 3;
        float turn = (180 - dragon.yBodyRot) * Mth.DEG_TO_RAD;
        float x = -at.x * size;
        float y = (1.501F - at.y) * size;
        float z = at.z * size;
        return dragon.position().add(x * Mth.cos(turn) + z * Mth.sin(turn), y, -x * Mth.sin(turn) + z * Mth.cos(turn));
    }

    /** 30 tied dragons ordered to sit, with the option off and on, three rounds; the first seconds of each settle. */
    private static int cost(int t0) {
        DevScene.at(t0, mc -> {
            IafConfig.tiedDragonsLieDown = false;
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
            DevScene.server(mc, p -> {
                DevScene.look(p, DevScene.stage.offset(0, 22, 44), DevScene.stage.offset(0, 0, 15));
                for (int i = 0; i < 30; i++) {
                    BlockPos at = DevScene.stage.offset(i % 6 * 14 - 35, 0, 25 - i / 6 * 12);
                    EntityDragonBase dragon = dragon(p, i % 3 == 0 ? IafEntityRegistry.FIRE_DRAGON.get() : i % 3 == 1 ? IafEntityRegistry.ICE_DRAGON.get() : IafEntityRegistry.LIGHTNING_DRAGON.get(), at, 80);
                    dragon.setNoAi(false);
                    dragon.setCommand(1);
                    dragon.setOrderedToSit(true);
                }
            });
        });
        int t = t0 + 160;
        for (int round = 1; round <= 3; round++) {
            for (boolean lying : new boolean[]{false, true}) {
                DevScene.at(t, mc -> IafConfig.tiedDragonsLieDown = lying);
                for (int s = 60; s <= 160; s += 20) {
                    DevScene.at(t + s, mc -> {
                        FPS.add(mc.getFps());
                        MSPT.add(mc.getSingleplayerServer().getAverageTickTimeNanos() / 1.0E6);
                    });
                }
                String name = "round " + round + (lying ? ", lying" : ", not lying");
                DevScene.at(t + 161, mc -> {
                    int down = 0;
                    int all = 0;
                    for (Entity e : mc.level.entitiesForRendering()) {
                        if (e instanceof EntityDragonBase dragon) {
                            all++;
                            down += dragon.lieProgress >= 20 ? 1 : 0;
                        }
                    }
                    double fps = FPS.stream().mapToInt(Integer::intValue).average().orElse(0);
                    DevScene.check("cost " + name, all == 30 && down == (lying ? 30 : 0), String.format("%d of %d down, %.0f fps, %.2f ms per frame, %.2f ms per tick", down, all, fps, 1000 / fps, MSPT.stream().mapToDouble(Double::doubleValue).average().orElse(0)));
                    FPS.clear();
                    MSPT.clear();
                });
                if (round == 1) {
                    DevScene.at(t + 159, mc -> DevScene.shot(mc, lying ? "lying_cost_on" : "lying_cost_off"));
                }
                t += 170;
            }
        }
        return t;
    }
}
