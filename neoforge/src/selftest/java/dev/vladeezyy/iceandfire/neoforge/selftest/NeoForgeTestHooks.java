package dev.vladeezyy.iceandfire.neoforge.selftest;

import com.github.alexthe666.iceandfire.IceAndFire;
import com.github.alexthe666.iceandfire.selftest.ConfigScene;
import com.github.alexthe666.iceandfire.selftest.DevScene;
import dev.vladeezyy.iceandfire.neoforge.NeoForgeTransfer;
import com.github.alexthe666.iceandfire.selftest.NetTest;
import com.github.alexthe666.iceandfire.selftest.SelfTest;
import com.github.alexthe666.iceandfire.selftest.StressTest;
import com.github.alexthe666.iceandfire.selftest.TagDump;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/** The common tests (common/src/selftest) on NeoForge's events; dev runs only */
@EventBusSubscriber(modid = IceAndFire.MODID)
public final class NeoForgeTestHooks {
    static {
        SelfTest.thaumaturge = ThaumaturgeCheck::run;
    }

    private NeoForgeTestHooks() {
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        SelfTest.LOADER_CHECKS = NeoForgeTestHooks::handlersAreFreed;
        SelfTest.onStarted(event.getServer());
        StressTest.onStarted(event.getServer());
        TagDump.onStarted(event.getServer());
    }

    /** The adapter cache of the item capabilities kept every handler, its block entity and its level for good */
    private static void handlersAreFreed(SelfTest.Checker checker) {
        List<java.lang.ref.WeakReference<Object>> handlers = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            var handler = new dev.vladeezyy.iceandfire.platform.transfer.ItemStackHandler(3);
            NeoForgeTransfer.toNeo(handler);
            handlers.add(new java.lang.ref.WeakReference<>(handler));
        }
        long left = 20;
        for (int i = 0; i < 10 && left > 0; i++) {
            System.gc();
            left = handlers.stream().filter(handler -> handler.get() != null).count();
        }
        checker.check("item handlers are freed after a hopper asked them", left == 0, left + " of 20 left");
    }

    @SubscribeEvent
    public static void onTickStart(ServerTickEvent.Pre event) {
        StressTest.onTickStart(event.getServer());
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        SelfTest.onTick(event.getServer());
        StressTest.onTick(event.getServer());
        NetTest.onServerTick(event.getServer());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        NetTest.onLogin(event.getEntity());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        NetTest.onLogout(event.getEntity());
    }

    @EventBusSubscriber(modid = IceAndFire.MODID, value = Dist.CLIENT)
    public static final class Client {
        static {
            ConfigScene.open = parent -> {
                ModContainer mod = ModList.get().getModContainerById(IceAndFire.MODID).orElseThrow();
                return IConfigScreenFactory.getForMod(mod.getModInfo()).orElseThrow().createScreen(mod, parent);
            };
            DevScene.OTHER_MODS = () -> {
                List<String> mods = new ArrayList<>();
                ModList.get().forEachModContainer((id, container) -> {
                    if (!List.of("minecraft", "neoforge", IceAndFire.MODID, "rampart").contains(id)) {
                        mods.add(id + " " + container.getModInfo().getVersion());
                    }
                });
                return mods;
            };
        }

        private Client() {
        }

        @SubscribeEvent
        public static void onClientTickPre(ClientTickEvent.Pre event) {
            NetTest.Client.onClientTickPre();
        }

        @SubscribeEvent
        public static void onClientTickPost(ClientTickEvent.Post event) {
            NetTest.Client.onClientTickPost();
            DevScene.onTick();
        }
    }
}
