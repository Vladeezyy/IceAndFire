package com.github.alexthe666.iceandfire.client;

import net.minecraft.world.item.ItemStack;
import dev.vladeezyy.iceandfire.bus.EventBusSubscriber;

import dev.vladeezyy.rampart.client.model.TabulaModel;
import com.github.alexthe666.iceandfire.IceAndFire;
import com.github.alexthe666.iceandfire.block.IafBlockRegistry;
import com.github.alexthe666.iceandfire.client.model.*;
import com.github.alexthe666.iceandfire.client.model.animator.FireDragonTabulaModelAnimator;
import com.github.alexthe666.iceandfire.client.model.animator.IceDragonTabulaModelAnimator;
import com.github.alexthe666.iceandfire.client.model.animator.LightningTabulaDragonAnimator;
import com.github.alexthe666.iceandfire.client.model.animator.SeaSerpentTabulaModelAnimator;
import com.github.alexthe666.iceandfire.client.model.util.*;
import com.github.alexthe666.iceandfire.client.render.entity.*;
import com.github.alexthe666.iceandfire.client.render.tile.*;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import com.github.alexthe666.iceandfire.entity.tile.IafTileEntityRegistry;
import com.github.alexthe666.iceandfire.item.IafItemRegistry;
import com.github.alexthe666.iceandfire.item.ItemDragonBow;
import com.github.alexthe666.iceandfire.item.ItemDragonHorn;
import com.github.alexthe666.iceandfire.item.ItemSummoningCrystal;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.world.item.Items;
import dev.vladeezyy.iceandfire.bus.Dist;
import dev.vladeezyy.iceandfire.bus.SubscribeEvent;
import dev.vladeezyy.iceandfire.bus.FMLClientSetupEvent;

import java.io.IOException;

@EventBusSubscriber(value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD, modid = IceAndFire.MODID)
public class IafClientSetup {

    public static TabulaModel FIRE_DRAGON_BASE_MODEL;
    public static TabulaModel ICE_DRAGON_BASE_MODEL;
    public static TabulaModel SEA_SERPENT_BASE_MODEL;
    public static TabulaModel LIGHTNING_DRAGON_BASE_MODEL;
    public static final Identifier GHOST_CHEST_LOCATION = Identifier.fromNamespaceAndPath(IceAndFire.MODID, "models/ghost/ghost_chest");
    public static final Identifier GHOST_CHEST_LEFT_LOCATION = Identifier.fromNamespaceAndPath(IceAndFire.MODID, "models/ghost/ghost_chest_left");
    public static final Identifier GHOST_CHEST_RIGHT_LOCATION = Identifier.fromNamespaceAndPath(IceAndFire.MODID, "models/ghost/ghost_chest_right");


    /** Puts an entry into a client registry (26.4: renderers, screens and item model types; the loaders fill them at their own time) */
    public interface ClientSink {
        <T> void register(ResourceKey<? extends Registry<T>> registry, Identifier id, T value);
    }

    private static <T extends Entity> void entity(ClientSink sink, EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
        sink.register(ClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type), renderer);
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> void blockEntity(ClientSink sink, BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> renderer) {
        sink.register(ClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), renderer);
    }

    public static void registerBlockEntityRenderers(ClientSink sink) {
        blockEntity(sink, IafTileEntityRegistry.PODIUM.get(), RenderPodium::new);
        blockEntity(sink, IafTileEntityRegistry.IAF_LECTERN.get(), RenderLectern::new);
        blockEntity(sink, IafTileEntityRegistry.EGG_IN_ICE.get(), RenderEggInIce::new);
        blockEntity(sink, IafTileEntityRegistry.PIXIE_HOUSE.get(), RenderPixieHouse::new);
        blockEntity(sink, IafTileEntityRegistry.PIXIE_JAR.get(), RenderJar::new);
        blockEntity(sink, IafTileEntityRegistry.DREAD_PORTAL.get(), RenderDreadPortal::new);
        blockEntity(sink, IafTileEntityRegistry.DREAD_SPAWNER.get(), RenderDreadSpawner::new);
        blockEntity(sink, IafTileEntityRegistry.GHOST_CHEST.get(), RenderGhostChest::new);
    }

    public static void registerEntityRenderers(ClientSink sink) {
        entity(sink, IafEntityRegistry.FIRE_DRAGON.get(), x -> new RenderDragonBase(x, FIRE_DRAGON_BASE_MODEL, 0));
        entity(sink, IafEntityRegistry.ICE_DRAGON.get(), manager -> new RenderDragonBase(manager, ICE_DRAGON_BASE_MODEL, 1));
        entity(sink, IafEntityRegistry.LIGHTNING_DRAGON.get(), manager -> new RenderLightningDragon(manager, LIGHTNING_DRAGON_BASE_MODEL, 2));
        entity(sink, IafEntityRegistry.DRAGON_EGG.get(), RenderDragonEgg::new);
        entity(sink, IafEntityRegistry.DRAGON_ARROW.get(), RenderDragonArrow::new);
        entity(sink, IafEntityRegistry.DRAGON_SKULL.get(), manager -> new RenderDragonSkull(manager, FIRE_DRAGON_BASE_MODEL, ICE_DRAGON_BASE_MODEL, LIGHTNING_DRAGON_BASE_MODEL));
        entity(sink, IafEntityRegistry.FIRE_DRAGON_CHARGE.get(), manager -> new RenderDragonFireCharge(manager, true));
        entity(sink, IafEntityRegistry.ICE_DRAGON_CHARGE.get(), manager -> new RenderDragonFireCharge(manager, false));
        entity(sink, IafEntityRegistry.LIGHTNING_DRAGON_CHARGE.get(), RenderDragonLightningCharge::new);
        entity(sink, IafEntityRegistry.HIPPOGRYPH_EGG.get(), ThrownItemRenderer::new);
        entity(sink, IafEntityRegistry.HIPPOGRYPH.get(), RenderHippogryph::new);
        entity(sink, IafEntityRegistry.STONE_STATUE.get(), RenderStoneStatue::new);
        entity(sink, IafEntityRegistry.GORGON.get(), RenderGorgon::new);
        entity(sink, IafEntityRegistry.PIXIE.get(), RenderPixie::new);
        entity(sink, IafEntityRegistry.CYCLOPS.get(), RenderCyclops::new);
        entity(sink, IafEntityRegistry.SIREN.get(), RenderSiren::new);
        entity(sink, IafEntityRegistry.HIPPOCAMPUS.get(), RenderHippocampus::new);
        entity(sink, IafEntityRegistry.DEATH_WORM.get(), RenderDeathWorm::new);
        entity(sink, IafEntityRegistry.DEATH_WORM_EGG.get(), ThrownItemRenderer::new);
        entity(sink, IafEntityRegistry.COCKATRICE.get(), RenderCockatrice::new);
        entity(sink, IafEntityRegistry.COCKATRICE_EGG.get(), ThrownItemRenderer::new);
        entity(sink, IafEntityRegistry.STYMPHALIAN_BIRD.get(), RenderStymphalianBird::new);
        entity(sink, IafEntityRegistry.STYMPHALIAN_FEATHER.get(), RenderStymphalianFeather::new);
        entity(sink, IafEntityRegistry.STYMPHALIAN_ARROW.get(), RenderStymphalianArrow::new);
        entity(sink, IafEntityRegistry.TROLL.get(), RenderTroll::new);
        entity(sink, IafEntityRegistry.MYRMEX_WORKER.get(), manager -> new RenderMyrmexBase(manager, new ModelMyrmexWorker(), 0.5F));
        entity(sink, IafEntityRegistry.MYRMEX_SOLDIER.get(), manager -> new RenderMyrmexBase(manager, new ModelMyrmexSoldier(), 0.75F));
        entity(sink, IafEntityRegistry.MYRMEX_QUEEN.get(), manager -> new RenderMyrmexBase(manager, new ModelMyrmexQueen(), 1.25F));
        entity(sink, IafEntityRegistry.MYRMEX_EGG.get(), RenderMyrmexEgg::new);
        entity(sink, IafEntityRegistry.MYRMEX_SENTINEL.get(), manager -> new RenderMyrmexBase(manager, new ModelMyrmexSentinel(), 0.85F));
        entity(sink, IafEntityRegistry.MYRMEX_ROYAL.get(), manager -> new RenderMyrmexBase(manager, new ModelMyrmexRoyal(), 0.75F));
        entity(sink, IafEntityRegistry.MYRMEX_SWARMER.get(), manager -> new RenderMyrmexBase(manager, new ModelMyrmexRoyal(), 0.25F));
        entity(sink, IafEntityRegistry.AMPHITHERE.get(), RenderAmphithere::new);
        entity(sink, IafEntityRegistry.AMPHITHERE_ARROW.get(), RenderAmphithereArrow::new);
        entity(sink, IafEntityRegistry.SEA_SERPENT.get(), manager -> new RenderSeaSerpent(manager, SEA_SERPENT_BASE_MODEL));
        entity(sink, IafEntityRegistry.SEA_SERPENT_BUBBLES.get(), RenderNothing::new);
        entity(sink, IafEntityRegistry.SEA_SERPENT_ARROW.get(), RenderSeaSerpentArrow::new);
        entity(sink, IafEntityRegistry.CHAIN_TIE.get(), RenderChainTie::new);
        entity(sink, IafEntityRegistry.PIXIE_CHARGE.get(), RenderNothing::new);
        entity(sink, IafEntityRegistry.TIDE_TRIDENT.get(), RenderTideTrident::new);
        entity(sink, IafEntityRegistry.MOB_SKULL.get(), manager -> new RenderMobSkull(manager, SEA_SERPENT_BASE_MODEL));
        entity(sink, IafEntityRegistry.DREAD_SCUTTLER.get(), RenderDreadScuttler::new);
        entity(sink, IafEntityRegistry.DREAD_GHOUL.get(), RenderDreadGhoul::new);
        entity(sink, IafEntityRegistry.DREAD_BEAST.get(), RenderDreadBeast::new);
        entity(sink, IafEntityRegistry.DREAD_THRALL.get(), RenderDreadThrall::new);
        entity(sink, IafEntityRegistry.DREAD_LICH.get(), RenderDreadLich::new);
        entity(sink, IafEntityRegistry.DREAD_LICH_SKULL.get(), RenderDreadLichSkull::new);
        entity(sink, IafEntityRegistry.DREAD_KNIGHT.get(), RenderDreadKnight::new);
        entity(sink, IafEntityRegistry.DREAD_HORSE.get(), RenderDreadHorse::new);
        entity(sink, IafEntityRegistry.HYDRA.get(), RenderHydra::new);
        entity(sink, IafEntityRegistry.HYDRA_BREATH.get(), RenderNothing::new);
        entity(sink, IafEntityRegistry.HYDRA_ARROW.get(), RenderHydraArrow::new);
        entity(sink, IafEntityRegistry.SLOW_MULTIPART.get(), RenderNothing::new);
        entity(sink, IafEntityRegistry.DRAGON_MULTIPART.get(), RenderNothing::new);
        entity(sink, IafEntityRegistry.CYCLOPS_MULTIPART.get(), RenderNothing::new);
        entity(sink, IafEntityRegistry.HYDRA_MULTIPART.get(), RenderNothing::new);
        entity(sink, IafEntityRegistry.GHOST.get(), RenderGhost::new);
        entity(sink, IafEntityRegistry.GHOST_SWORD.get(), RenderGhostSword::new);
    }


    @SubscribeEvent
    public static void setupClient(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            EnumSeaSerpentAnimations.initializeSerpentModels();
            DragonAnimationsLibrary.register(EnumDragonPoses.values(), EnumDragonModelTypes.values());

            try {
                SEA_SERPENT_BASE_MODEL = new TabulaModel(TabulaModelHandlerHelper.loadTabulaModel("/assets/iceandfire/models/tabula/seaserpent/seaserpent_base"), new SeaSerpentTabulaModelAnimator());
                FIRE_DRAGON_BASE_MODEL = new TabulaModel(TabulaModelHandlerHelper.loadTabulaModel("/assets/iceandfire/models/tabula/firedragon/firedragon_ground"), new FireDragonTabulaModelAnimator());
                ICE_DRAGON_BASE_MODEL = new TabulaModel(TabulaModelHandlerHelper.loadTabulaModel("/assets/iceandfire/models/tabula/icedragon/icedragon_ground"), new IceDragonTabulaModelAnimator());
                LIGHTNING_DRAGON_BASE_MODEL = new TabulaModel(TabulaModelHandlerHelper.loadTabulaModel("/assets/iceandfire/models/tabula/lightningdragon/lightningdragon_ground"), new LightningTabulaDragonAnimator());
            } catch (IOException e) {
                e.printStackTrace();
            }

        // 26.x: the item properties are item definitions (assets/iceandfire/items, IafItemModels)
        });
    }

}
