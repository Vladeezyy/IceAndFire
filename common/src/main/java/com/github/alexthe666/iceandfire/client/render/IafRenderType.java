package com.github.alexthe666.iceandfire.client.render;

import com.github.alexthe666.iceandfire.IceAndFire;
import com.github.alexthe666.iceandfire.client.render.tile.RenderDreadPortal;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.util.function.Function;

/**
 * The mod's render types on 26.x pipelines (1.21.1 built them from render state shards): the ghost's blending, the
 * stone crack overlay and the Dreadlands portal shader; the rest are vanilla types with the same shader and states.
 */
public final class IafRenderType {

    private static final Identifier STONE_TEXTURE = Identifier.parse("textures/block/stone.png");

    /** The vanilla entity pipeline (cutout, no cull, per-face lighting) with the uniforms of vanilla's entity snippet */
    // 26.2: vanilla's entity_cutout (bind group layouts in its order: globals, matrices, fog, lighting, samplers)
    private static final RenderPipeline.Snippet ENTITY_SNIPPET = RenderPipeline.builder()
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.FOG)
        .withVertexShader("core/entity")
        .withFragmentShader("core/entity")
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withBindGroupLayout(BindGroupLayouts.LIGHTING)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
        .withVertexBinding(0, DefaultVertexFormat.ENTITY)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withShaderDefine("ALPHA_CUTOUT", 0.1F)
        .withShaderDefine("PER_FACE_LIGHTING")
        .withBindGroupLayout(BindGroupLayouts.SAMPLER1)
        .withCull(false)
        .buildSnippet();

    /** The ghost: premultiplied blending (ONE, ONE_MINUS_SRC_ALPHA) as the original's ghost transparency */
    private static final RenderPipeline GHOST_PIPELINE = RenderPipeline.builder(ENTITY_SNIPPET)
        .withLocation(id("pipeline/ghost"))
        // its own blending only: a second withColorTargetState(DEFAULT) after it (26.3 port) drew the ghost opaque
        .withColorTargetState(new ColorTargetState(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA)))
        .withDepthStencilState(DepthStencilState.DEFAULT)
        .build();
    /** What the ghost is drawn with when "Improved Transparency" is on: a type that blends and has none crashes the game (#14) */
    private static final OitPipelineSet OIT_GHOST = OitPipelineSet.builder(IceAndFire.MODID + "/ghost", RenderPipeline.builder(ENTITY_SNIPPET)).build();
    private static final DepthStencilState ON_THE_STATUE = new DepthStencilState(CompareOp.EQUAL, false);
    /** The crack overlay of a stone statue: translucent, only where the statue already is (equal depth) */
    private static final RenderPipeline STONE_CRACK_PIPELINE = RenderPipeline.builder(ENTITY_SNIPPET)
        .withLocation(id("pipeline/stone_crack"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withDepthStencilState(ON_THE_STATUE)
        .build();
    private static final OitPipelineSet OIT_STONE_CRACK = OitPipelineSet.builder(IceAndFire.MODID + "/stone_crack", RenderPipeline.builder(ENTITY_SNIPPET))
        .withDepthBoundsModifier(pass -> pass.withDepthStencilState(ON_THE_STATUE))
        .withTransmittanceModifier(pass -> pass.withDepthStencilState(ON_THE_STATUE))
        .withAccumulateModifier(pass -> pass.withDepthStencilState(ON_THE_STATUE))
        .build();
    /** The Dreadlands portal: assets/iceandfire/shaders/core/rendertype_dread_portal.* (5 layers as the original) */
    private static final RenderPipeline DREAD_PORTAL_PIPELINE = RenderPipeline.builder()
        // 26.2: as vanilla's end portal snippet
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.FOG)
        .withLocation(id("pipeline/dread_portal"))
        .withVertexShader(id("core/rendertype_dread_portal"))
        .withFragmentShader(id("core/rendertype_dread_portal"))
        .withShaderDefine("PORTAL_LAYERS", 5)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withDepthStencilState(DepthStencilState.DEFAULT)
        .build();

    private static final RenderType DREADLANDS_PORTAL = RenderType.create("dreadlands_portal", RenderSetup.builder(DREAD_PORTAL_PIPELINE)
        .withTexture("Sampler0", RenderDreadPortal.DREAD_PORTAL_BACKGROUND)
        .withTexture("Sampler1", RenderDreadPortal.DREAD_PORTAL)
        .createRenderSetup());

    private static final Function<Identifier, RenderType> GHOST = Util.memoize(texture -> RenderType.create("ghost_iaf",
        RenderSetup.builder(GHOST_PIPELINE).setOitPipelines(OIT_GHOST).withTexture("Sampler0", texture).useLightmap().useOverlay().sortOnUpload().createRenderSetup()));
    private static final Function<Identifier, RenderType> STONE_CRACK = Util.memoize(texture -> RenderType.create("stone_entity_type_crack",
        RenderSetup.builder(STONE_CRACK_PIPELINE).setOitPipelines(OIT_STONE_CRACK).withTexture("Sampler0", texture).useLightmap().useOverlay().sortOnUpload().createRenderSetup()));

    private IafRenderType() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(IceAndFire.MODID, path);
    }

    /** Pipelines the loader registers (NeoForge: RegisterRenderPipelinesEvent; Fabric precompiles them on use) */
    public static RenderPipeline[] pipelines() {
        return new RenderPipeline[]{GHOST_PIPELINE, STONE_CRACK_PIPELINE, DREAD_PORTAL_PIPELINE};
    }

    public static RenderType getGhost(Identifier locationIn) {
        return GHOST.apply(locationIn);
    }

    /** The ghost by day: vanilla's translucent entity (the original: cutout no-cull shader, translucent, no cull) */
    public static RenderType getGhostDaytime(Identifier locationIn) {
        return RenderTypes.entityTranslucent(locationIn);
    }

    public static RenderType getDreadlandsPortal() {
        return DREADLANDS_PORTAL;
    }

    /** A mob turned to stone: the stone texture with the cutout entity shader, culled (the original's state) */
    public static RenderType getStoneMobRenderType(float x, float y) {
        return RenderTypes.entityCutoutCull(STONE_TEXTURE);
    }

    /** Ice of a frozen mob: the translucent beacon beam shader (as the original) */
    public static RenderType getIce(Identifier locationIn) {
        return RenderTypes.beaconBeam(locationIn, true);
    }

    public static RenderType getStoneCrackRenderType(Identifier crackTex) {
        return STONE_CRACK.apply(crackTex);
    }
}
