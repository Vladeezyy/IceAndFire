package com.github.alexthe666.iceandfire.client.render.entity;
import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.github.alexthe666.iceandfire.IafConfig;
import com.github.alexthe666.iceandfire.IceAndFire;
import com.mojang.math.Axis;
import net.minecraft.world.phys.Vec3;
import com.github.alexthe666.iceandfire.entity.EntityChainTie;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.github.alexthe666.iceandfire.client.render.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;

public class RenderChain {

    private static final Identifier TEXTURE = Identifier.parse("iceandfire:textures/models/misc/chain_link.png");

    public static void render(LivingEntity entityLivingIn, float partialTicks, PoseStack matrixStackIn, MultiBufferSource bufferIn, int lightIn, List<Entity> chainedTo) {
        for (Entity chainTarget : chainedTo) {
            if (chainTarget == null) {
                IceAndFire.LOGGER.warn("Found null value in list of target entities");
                continue;
            }
            try {
                if (IafConfig.realisticChains) {
                    renderHanging(entityLivingIn, partialTicks, matrixStackIn, bufferIn, lightIn, chainTarget);
                } else {
                    renderStraight(entityLivingIn, partialTicks, matrixStackIn, bufferIn, lightIn, chainTarget);
                }
            } catch (Exception e) {
                IceAndFire.LOGGER.warn("Could not render chain link for {} connected to {}", entityLivingIn.toString(), chainTarget.toString());
            }
        }
    }

    /** Half the width of a side of the chain; its links take the middle third */
    private static final float HALF_WIDTH = 0.2F;
    /** How far a chain on the ground lies above it */
    private static final float ABOVE_GROUND = 0.1F;
    /** The length a chain holds at (ChainData): the closer the ends, the deeper it hangs */
    private static final float LENGTH = 7.0F;
    private static final int MAX_SEGMENTS = 10;
    /** Farther than this from the camera (squared) the sag gets by with 3 segments */
    private static final float FAR = 32.0F * 32.0F;

    /** From the mob to the other end, hanging in the vertical plane between them and lying on the ground where it reaches it. */
    private static <E extends Entity> void renderHanging(LivingEntity entityLivingIn, float partialTicks, PoseStack matrixStackIn, MultiBufferSource bufferIn, int lightIn, E chainTarget) {
        // all relative to the mob's feet, where the pose is
        float toX = (float) (Mth.lerp(partialTicks, chainTarget.xOld, chainTarget.getX()) - Mth.lerp(partialTicks, entityLivingIn.xOld, entityLivingIn.getX()));
        float feetY = (float) (Mth.lerp(partialTicks, chainTarget.yOld, chainTarget.getY()) - Mth.lerp(partialTicks, entityLivingIn.yOld, entityLivingIn.getY()));
        float toZ = (float) (Mth.lerp(partialTicks, chainTarget.zOld, chainTarget.getZ()) - Mth.lerp(partialTicks, entityLivingIn.zOld, entityLivingIn.getZ()));
        float toY = feetY + chainTarget.getBbHeight() * 0.5F;
        if (chainTarget instanceof EntityChainTie tie) {
            toY = feetY + (float) tie.getChainHeight();
            // a knot's position is the middle of its block
            feetY -= 0.5F;
        }

        float fromX = 0;
        float fromY = entityLivingIn.getBbHeight() * 0.4F;
        float fromZ = 0;
        if (entityLivingIn instanceof EntityDragonBase dragon) {
            // the nearest place of the body between the root of the tail and the neck, on the side of the other end
            float size = dragon.getRenderSize() / 3;
            float yaw = Mth.rotLerp(partialTicks, dragon.yBodyRotO, dragon.yBodyRot) * Mth.DEG_TO_RAD;
            float sin = Mth.sin(yaw);
            float cos = Mth.cos(yaw);
            float along = Math.clamp(toZ * cos - toX * sin, -0.75F * size, 0.85F * size);
            float across = Math.clamp(toX * cos + toZ * sin, -0.15F * size, 0.15F * size);
            fromX = across * cos - along * sin;
            fromZ = across * sin + along * cos;
            float low = Math.max(dragon.modelDeadProgress, Math.max(dragon.lieProgress, Math.max(dragon.sleepProgress, dragon.sitProgress))) / 20.0F;
            fromY = size * (0.7F - 0.4F * low);
        }

        float dx = toX - fromX;
        float dy = toY - fromY;
        float dz = toZ - fromZ;
        float flat = Mth.sqrt(dx * dx + dz * dz);
        float distance = Mth.sqrt(flat * flat + dy * dy);
        // a flat parabola of this length
        float sag = distance < LENGTH ? Mth.sqrt(0.375F * distance * (LENGTH - distance)) : 0;
        PoseStack.Pose pose = matrixStackIn.last();
        Matrix4f matrix = pose.pose();
        int segments = sag < 0.1F ? 1 : Math.clamp(Mth.ceil(distance * 1.5F), 3, matrix.m30() * matrix.m30() + matrix.m31() * matrix.m31() + matrix.m32() * matrix.m32() > FAR ? 3 : MAX_SEGMENTS);

        // the two sides of the chain: one level, one in the plane it hangs in
        float sideX = flat > 1.0E-3F ? -dz / flat * HALF_WIDTH : HALF_WIDTH;
        float sideZ = flat > 1.0E-3F ? dx / flat * HALF_WIDTH : 0;

        VertexConsumer buffer = bufferIn.getBuffer(RenderTypes.entityCutout(getTexture()));
        // from the other end, so that the links stay in place there while the mob moves
        float x = toX;
        float y = toY;
        float z = toZ;
        float upX = 0;
        float upY = 0;
        float upZ = 0;
        float v = 0;
        for (int i = 0; i <= segments; i++) {
            float t = 1 - (float) i / segments;
            float line = fromY + dy * t;
            float hung = line - 4 * sag * t * (1 - t);
            float nextY = Math.max(hung, Math.min(line, feetY * t + ABOVE_GROUND));
            float nextX = fromX + dx * t;
            float nextZ = fromZ + dz * t;
            // straight up from the chain, in its plane
            float rise = nextY > hung ? feetY : dy - 4 * sag * (1 - 2 * t);
            float scale = HALF_WIDTH / Math.max(Mth.sqrt(flat * flat + rise * rise), 1.0E-3F);
            float nextUpX = flat > 1.0E-3F ? -dx / flat * rise * scale : 0;
            float nextUpY = flat * scale;
            float nextUpZ = flat > 1.0E-3F ? -dz / flat * rise * scale : HALF_WIDTH;
            if (i > 0) {
                float nextV = v + Mth.sqrt((nextX - x) * (nextX - x) + (nextY - y) * (nextY - y) + (nextZ - z) * (nextZ - z));
                vertex(buffer, matrix, pose, nextX + sideX, nextY, nextZ + sideZ, 255, 255, 255, 0.4999F, nextV, lightIn);
                vertex(buffer, matrix, pose, x + sideX, y, z + sideZ, 255, 255, 255, 0.4999F, v, lightIn);
                vertex(buffer, matrix, pose, x - sideX, y, z - sideZ, 255, 255, 255, 0.0F, v, lightIn);
                vertex(buffer, matrix, pose, nextX - sideX, nextY, nextZ - sideZ, 255, 255, 255, 0.0F, nextV, lightIn);

                vertex(buffer, matrix, pose, nextX + nextUpX, nextY + nextUpY, nextZ + nextUpZ, 255, 255, 255, 0.4999F, nextV + 0.75F, lightIn);
                vertex(buffer, matrix, pose, x + upX, y + upY, z + upZ, 255, 255, 255, 0.4999F, v + 0.75F, lightIn);
                vertex(buffer, matrix, pose, x - upX, y - upY, z - upZ, 255, 255, 255, 0.0F, v + 0.75F, lightIn);
                vertex(buffer, matrix, pose, nextX - nextUpX, nextY - nextUpY, nextZ - nextUpZ, 255, 255, 255, 0.0F, nextV + 0.75F, lightIn);
                v = nextV;
            }
            x = nextX;
            y = nextY;
            z = nextZ;
            upX = nextUpX;
            upY = nextUpY;
            upZ = nextUpZ;
        }
    }

    /** The straight chain of the original, from the middle of the mob to the middle of the other end. */
    private static <E extends Entity> void renderStraight(LivingEntity entityLivingIn, float partialTicks, PoseStack matrixStackIn, MultiBufferSource bufferIn, int lightIn, E chainTarget) {
        // Most of this code stems from the guardian lasers
        float f3 = entityLivingIn.getBbHeight() * 0.4f;
        matrixStackIn.pushPose();
        matrixStackIn.translate(0.0D, f3, 0.0D);
        Vec3 vector3d = getPosition(chainTarget, (double) chainTarget.getBbHeight() * 0.5D, partialTicks);
        Vec3 vector3d1 = getPosition(entityLivingIn, f3, partialTicks);
        Vec3 vector3d2 = vector3d.subtract(vector3d1);
        float f4 = (float) (vector3d2.length() + 0.0D);
        vector3d2 = vector3d2.normalize();
        float f5 = (float) Math.acos(vector3d2.y);
        float f6 = (float) Math.atan2(vector3d2.z, vector3d2.x);
        matrixStackIn.mulPose(Axis.YP.rotation((float) Math.PI / 2.0F - f6));
        matrixStackIn.mulPose(Axis.XP.rotation(f5));
        float f7 = -1.0F;
        int j = 255;
        int k = 255;
        int l = 255;
        float f19 = 0;
        float f20 = 0.2F;
        float f21 = 0F;
        float f22 = -0.2F;
        float f23 = Mth.cos(f7 + ((float) Math.PI / 2F)) * 0.2F;
        float f24 = Mth.sin(f7 + ((float) Math.PI / 2F)) * 0.2F;
        float f25 = Mth.cos(f7 + ((float) Math.PI * 1.5F)) * 0.2F;
        float f26 = Mth.sin(f7 + ((float) Math.PI * 1.5F)) * 0.2F;
        float f29 = 0;
        float f30 = f4 + f29;
        float f32 = 0.75F;
        float f31 = f4 + f32;

        VertexConsumer ivertexbuilder = bufferIn.getBuffer(RenderTypes.entityCutout(getTexture()));
        PoseStack.Pose matrixstack$entry = matrixStackIn.last();
        Matrix4f matrix4f = matrixstack$entry.pose();
        PoseStack.Pose matrix3f = matrixstack$entry;
        matrixStackIn.pushPose();
        vertex(ivertexbuilder, matrix4f, matrix3f, f19, f4, f20, j, k, l, 0.4999F, f30, lightIn);
        vertex(ivertexbuilder, matrix4f, matrix3f, f19, 0.0F, f20, j, k, l, 0.4999F, f29, lightIn);
        vertex(ivertexbuilder, matrix4f, matrix3f, f21, 0.0F, f22, j, k, l, 0.0F, f29, lightIn);
        vertex(ivertexbuilder, matrix4f, matrix3f, f21, f4, f22, j, k, l, 0.0F, f30, lightIn);

        vertex(ivertexbuilder, matrix4f, matrix3f, f23, f4, f24, j, k, l, 0.4999F, f31, lightIn);
        vertex(ivertexbuilder, matrix4f, matrix3f, f23, 0.0F, f24, j, k, l, 0.4999F, f32, lightIn);
        vertex(ivertexbuilder, matrix4f, matrix3f, f25, 0.0F, f26, j, k, l, 0.0F, f32, lightIn);
        vertex(ivertexbuilder, matrix4f, matrix3f, f25, f4, f26, j, k, l, 0.0F, f31, lightIn);
        matrixStackIn.popPose();
        matrixStackIn.popPose();
    }

    private static Vec3 getPosition(Entity LivingEntityIn, double p_177110_2_, float p_177110_4_) {
        double d0 = LivingEntityIn.xOld + (LivingEntityIn.getX() - LivingEntityIn.xOld) * (double) p_177110_4_;
        double d1 = p_177110_2_ + LivingEntityIn.yOld + (LivingEntityIn.getY() - LivingEntityIn.yOld) * (double) p_177110_4_;
        double d2 = LivingEntityIn.zOld + (LivingEntityIn.getZ() - LivingEntityIn.zOld) * (double) p_177110_4_;
        return new Vec3(d0, d1, d2);
    }

    private static void vertex(VertexConsumer p_229108_0_, Matrix4f p_229108_1_, PoseStack.Pose p_229108_2_, float p_229108_3_, float p_229108_4_, float p_229108_5_, int p_229108_6_, int p_229108_7_, int p_229108_8_, float p_229108_9_, float p_229108_10_, int packedLight) {
        p_229108_0_.addVertex(p_229108_1_, p_229108_3_, p_229108_4_, p_229108_5_).setColor(p_229108_6_, p_229108_7_, p_229108_8_, 255).setUv(p_229108_9_, p_229108_10_).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(p_229108_2_, 0.0F, 1.0F, 0.0F);
    }

    public static Identifier getTexture() {
        return TEXTURE;
    }
}
