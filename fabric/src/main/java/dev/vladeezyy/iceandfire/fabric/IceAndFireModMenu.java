package dev.vladeezyy.iceandfire.fabric;

import com.github.alexthe666.iceandfire.client.gui.IafConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** The settings button in Mod Menu's mod list; not loaded without Mod Menu */
public final class IceAndFireModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return IafConfigScreen::new;
    }
}
