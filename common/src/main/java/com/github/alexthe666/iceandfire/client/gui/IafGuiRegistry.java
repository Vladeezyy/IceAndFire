package com.github.alexthe666.iceandfire.client.gui;

import com.github.alexthe666.iceandfire.client.IafClientSetup;
import com.github.alexthe666.iceandfire.inventory.IafContainerRegistry;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public class IafGuiRegistry {

    private static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void screen(IafClientSetup.ClientSink sink, MenuType<? extends M> type, MenuScreens.ScreenConstructor<M, U> constructor) {
        sink.register(ClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(type), constructor);
    }

    public static void register(IafClientSetup.ClientSink sink) {
        screen(sink, IafContainerRegistry.IAF_LECTERN_CONTAINER.get(), GuiLectern::new);
        screen(sink, IafContainerRegistry.PODIUM_CONTAINER.get(), GuiPodium::new);
        screen(sink, IafContainerRegistry.DRAGON_CONTAINER.get(), GuiDragon::new);
        screen(sink, IafContainerRegistry.HIPPOGRYPH_CONTAINER.get(), GuiHippogryph::new);
        screen(sink, IafContainerRegistry.HIPPOCAMPUS_CONTAINER.get(), GuiHippocampus::new);
        screen(sink, IafContainerRegistry.DRAGON_FORGE_CONTAINER.get(), GuiDragonForge::new);
    }
}
