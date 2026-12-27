package com.github.alexthe666.iceandfire.client.render.entity;

import net.minecraft.util.FastColor;
import com.github.alexthe666.iceandfire.client.model.ModelChainAnchor;
import com.github.alexthe666.iceandfire.client.model.ModelChainTie;
import com.github.alexthe666.iceandfire.entity.EntityChainTie;
import dev.vladeezyy.rampart.client.model.basic.BasicEntityModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;


public class RenderChainTie extends EntityRenderer<EntityChainTie> {
    private static final ResourceLocation TEXTURE = ResourceLocation.parse("iceandfire:textures/models/misc/chain_tie.png");
    private static final ResourceLocation ANCHOR_TEXTURE = ResourceLocation.parse("iceandfire:textures/models/misc/chain_anchor.png");
    private final ModelChainTie leashKnotModel = new ModelChainTie();
    private final ModelChainAnchor anchorModel = new ModelChainAnchor();

    public RenderChainTie(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(@NotNull EntityChainTie entityIn, float entityYaw, float partialTicks, PoseStack matrixStackIn, MultiBufferSource bufferIn, int packedLightIn) {
        matrixStackIn.pushPose();
        matrixStackIn.translate(0, 0.5F, 0);
        matrixStackIn.scale(-1.0F, -1.0F, 1.0F);
        BasicEntityModel<EntityChainTie> model = entityIn.isAnchor() ? this.anchorModel : this.leashKnotModel;
        model.setupAnim(entityIn, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        VertexConsumer ivertexbuilder = bufferIn.getBuffer(RenderType.entityCutoutNoCull(this.getTextureLocation(entityIn)));
        model.renderToBuffer(matrixStackIn, ivertexbuilder, packedLightIn, OverlayTexture.NO_OVERLAY, -1);
        matrixStackIn.popPose();
        super.render(entityIn, entityYaw, partialTicks, matrixStackIn, bufferIn, packedLightIn);
    }

    /**
     * Returns the location of an entity's texture.
     */
    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull EntityChainTie entity) {
        return entity.isAnchor() ? ANCHOR_TEXTURE : TEXTURE;
    }
}