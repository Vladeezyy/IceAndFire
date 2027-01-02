package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.vladeezyy.rampart.client.model.AdvancedModelBox;
import dev.vladeezyy.rampart.client.model.TabulaModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * SCENE_ONLY=flight: the mouth of the model against the one the breath starts from (getHeadPosition), in every pose of the air
 * and at every pitch, then on dragons flying at targets above and below them. In blocks of a dragon of the model's own size.
 */
class FlightScene {
    static final boolean ONLY = "flight".equals(System.getenv("SCENE_ONLY"));
    private static final List<LivingEntity> TARGETS = new ArrayList<>();
    /** By kind: frames, sum and most of the distance, sum and most of it while breathing, lowest and highest pitch */
    private static final Map<String, double[]> LIVE = new TreeMap<>();

    private static final Map<Integer, Vec3> LAST = new java.util.HashMap<>();

    static int steps(int t0) {
        DevScene.at(t0, FlightScene::poses);
        DevScene.at(t0 + 5, mc -> DevScene.server(mc, FlightScene::dragons));
        // one after another: a dragon out of sight is not posed
        for (int t = t0 + 15; t < t0 + 700; t += 4) {
            int kind = (t - t0) / 78 % 3;
            DevScene.at(t, mc -> DevScene.server(mc, p -> follow(p, kind)));
        }
        for (int t = t0 + 40; t < t0 + 700; t += 2) {
            DevScene.at(t, mc -> {
                DevScene.server(mc, FlightScene::fight);
                live(mc);
            });
        }
        for (int t = t0 + 100; t < t0 + 700; t += 100) {
            String name = "flight_" + (t - t0);
            DevScene.at(t, mc -> DevScene.shot(mc, name));
        }
        DevScene.at(t0 + 701, mc -> {
            for (EntityType<?> kind : kinds()) {
                double[] far = LIVE.getOrDefault(name(kind), new double[]{0, 9, 9, 0, 9, 9, 0, 0});
                DevScene.check("live " + name(kind) + ": the breath leaves the mouth", far[0] >= 10 && far[1] / far[0] < 0.3, String.format("%.0f frames in the air, %.2f apart on average, %.2f at most; breathing %.0f frames, %.2f and %.2f; pitch %.0f to %.0f",
                    far[0], far[1] / far[0], far[2], far[3], far[4] / Math.max(far[3], 1), far[5], far[6], far[7]));
            }
        });
        return t0 + 710;
    }

    /** Not a constant: the class is loaded before the entities are registered */
    private static List<EntityType<? extends EntityDragonBase>> kinds() {
        return List.of(IafEntityRegistry.FIRE_DRAGON.get(), IafEntityRegistry.ICE_DRAGON.get(), IafEntityRegistry.LIGHTNING_DRAGON.get());
    }

    private static String name(EntityType<?> kind) {
        return EntityType.getKey(kind).getPath();
    }

    @SuppressWarnings("unchecked")
    private static void poses(Minecraft mc) {
        for (EntityType<? extends EntityDragonBase> type : kinds()) {
            StringBuilder worst = new StringBuilder();
            double most = 0;
            for (float[] pose : new float[][]{{0, 20, 0}, {20, 0, 0}, {10, 10, 0}, {0, 20, 10}}) {
                for (float breath : new float[]{0, 10}) {
                    EntityDragonBase dragon = type.create(mc.level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
                    dragon.setId(-20);
                    dragon.setAgeInDays(100);
                    dragon.hoverProgress = dragon.prevAnimationProgresses[2] = pose[0];
                    dragon.flyProgress = dragon.prevAnimationProgresses[3] = pose[1];
                    dragon.diveProgress = dragon.prevDiveProgress = pose[2];
                    dragon.fireBreathProgress = dragon.prevFireBreathProgress = dragon.prevAnimationProgresses[4] = breath;
                    dragon.setHovering(pose[0] > 0);
                    dragon.setFlying(pose[1] > 0);
                    worst.append(String.format("; hover %.0f fly %.0f dive %.0f breath %.0f:", pose[0], pose[1], pose[2], breath));
                    for (int pitch = -60; pitch <= 40; pitch += 20) {
                        dragon.setDragonPitch(pitch);
                        Vec3 drawn = Vec3.ZERO;
                        int n = 0;
                        // the middle of the wing beats and of the bobbing
                        for (int c = 0; c < 60; c += 5) {
                            for (int age = 0; age < 126; age += 7) {
                                dragon.flightCycle = c;
                                com.github.alexthe666.iceandfire.client.model.animator.DragonTabulaModelAnimator.newPoseEpoch();
                                model(mc, dragon).setupAnim(dragon, 0, 0, age, 0, 0);
                                drawn = drawn.add(mouth(model(mc, dragon), dragon));
                                n++;
                            }
                        }
                        Vec3 off = dragon.getHeadPosition().subtract(drawn.scale(1.0 / n)).scale(3 / dragon.getRenderSize());
                        // the neck sways to the sides as it turns, the breath does not
                        most = Math.max(most, Math.hypot(off.y, off.z));
                        worst.append(String.format(" %d° %.2f up %.2f front", pitch, off.y, off.z));
                    }
                }
            }
            DevScene.check("poses of the " + name(type) + ": the breath leaves the mouth", most < 0.15, String.format("%.2f apart at most", most) + worst);
        }
    }

    private static AABB box() {
        return new AABB(DevScene.stage).inflate(150, 100, 150);
    }

    private static void dragons(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        for (int i = 0; i < 3; i++) {
            BlockPos at = DevScene.stage.offset(i * 40 - 40, 25, 0);
            EntityDragonBase dragon = (EntityDragonBase) DevScene.place(level, kinds().get(i), at, 0);
            dragon.setAgeInDays(80);
            dragon.setNoAi(false);
            dragon.setFlying(true);
            for (int k = 0; k < 2; k++) {
                LivingEntity target = (LivingEntity) DevScene.place(level, net.minecraft.world.entity.EntityTypes.IRON_GOLEM, at.offset(0, k == 0 ? -20 : 22, 28), 180);
                target.setNoGravity(true);
                target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
                target.setHealth(1024);
                TARGETS.add(target);
            }
        }
    }

    private static void follow(ServerPlayer player, int kind) {
        for (EntityDragonBase dragon : ((ServerLevel) player.level()).getEntitiesOfClass(EntityDragonBase.class, box())) {
            if (dragon.getType() == kinds().get(kind)) {
                DevScene.look(player, dragon.blockPosition().offset(38, 4, 0), dragon.blockPosition().offset(0, 3, 0));
            }
        }
    }

    /** In the air, by turns at the target below and the one above */
    private static void fight(ServerPlayer player) {
        for (EntityDragonBase dragon : ((ServerLevel) player.level()).getEntitiesOfClass(EntityDragonBase.class, box())) {
            int kind = kinds().indexOf(dragon.getType());
            BlockPos home = DevScene.stage.offset(kind * 40 - 40, 25, 0);
            if (dragon.blockPosition().distSqr(home) > 40 * 40) {
                // gone off chasing: the camera would lose it
                dragon.setPos(home.getX(), home.getY(), home.getZ());
            }
            LivingEntity target = TARGETS.get(kind * 2 + dragon.tickCount / 110 % 2);
            target.setHealth(1024);
            if (!dragon.isFlying() && !dragon.isHovering()) {
                dragon.setFlying(true);
            }
            dragon.usingGroundAttack = false;
            dragon.airAttack = com.github.alexthe666.iceandfire.entity.IafDragonAttacks.Air.SCORCH_STREAM;
            dragon.setTarget(target);
        }
    }

    private static void live(Minecraft mc) {
        for (Entity e : mc.level.entitiesForRendering()) {
            // not in a bite or a roar: those swing the head
            if (e instanceof EntityDragonBase dragon && dragon.flyProgress + dragon.hoverProgress >= 20 && dragon.getAnimation() == EntityDragonBase.NO_ANIMATION) {
                Vec3 inModel = mouth(model(mc, dragon), dragon).subtract(dragon.position()).yRot(dragon.yBodyRot * net.minecraft.util.Mth.DEG_TO_RAD).xRot(dragon.getDragonPitch() * net.minecraft.util.Mth.DEG_TO_RAD);
                Vec3 before = LAST.put(dragon.getId(), inModel);
                if (before != null && before.distanceTo(inModel) < 1.0E-3) {
                    // out of sight: nothing poses the model
                    continue;
                }
                Vec3 apart = dragon.getHeadPosition().subtract(mouth(model(mc, dragon), dragon)).yRot(dragon.yBodyRot * net.minecraft.util.Mth.DEG_TO_RAD);
                // without the sway of the neck to the sides
                double off = Math.hypot(apart.y, apart.z) * 3 / dragon.getRenderSize();
                double[] far = LIVE.computeIfAbsent(name(dragon.getType()), k -> new double[8]);
                far[0]++;
                far[1] += off;
                far[2] = Math.max(far[2], off);
                if (dragon.isActuallyBreathingFire()) {
                    far[3]++;
                    far[4] += off;
                    far[5] = Math.max(far[5], off);
                }
                far[6] = Math.min(far[6], dragon.getDragonPitch());
                far[7] = Math.max(far[7], dragon.getDragonPitch());
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static TabulaModel model(Minecraft mc, EntityDragonBase dragon) {
        return (TabulaModel) ((LivingEntityRenderer<?, ?, ?>) mc.getEntityRenderDispatcher().getRenderer(dragon)).getModel();
    }

    /** Where the model has the mouth now, moved as LivingEntityRenderer and RenderDragonBase do */
    private static Vec3 mouth(TabulaModel model, EntityDragonBase dragon) {
        PoseStack pose = new PoseStack();
        pose.mulPose(Axis.YP.rotationDegrees(180 - dragon.yBodyRot));
        pose.scale(-1, -1, 1);
        pose.mulPose(Axis.XP.rotationDegrees(dragon.getDragonPitch()));
        float size = dragon.getRenderSize() / 3;
        pose.scale(size, size, size);
        pose.translate(0, -1.501F, 0);
        List<AdvancedModelBox> chain = new ArrayList<>();
        for (AdvancedModelBox box = model.getCube("Head"); box != null; box = box.getParent()) {
            chain.add(0, box);
        }
        chain.forEach(box -> box.translateAndRotate(pose));
        Vector3f at = pose.last().pose().transformPosition(new Vector3f(0, 0.7F / 16, -7.8F / 16));
        return dragon.position().add(at.x, at.y, at.z);
    }
}
