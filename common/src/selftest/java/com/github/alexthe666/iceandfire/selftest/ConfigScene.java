package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.IafConfig;
import com.github.alexthe666.iceandfire.client.gui.IafConfigScreen;
import com.github.alexthe666.iceandfire.config.ConfigHolder;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.CommonComponents;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * SCENE_ONLY=config tools/scenetest.sh (Fabric: -Pwith_modmenu): the settings screen as the loader's mod list opens it, used with
 * clicks and typing: search, a switch, a number, a wrong number, reset, cancel; the values in the game and in the file.
 */
public final class ConfigScene {
    static final boolean ONLY = "config".equals(System.getenv("SCENE_ONLY"));
    /** The screen of the mod list for its parent, set by the loader's test wiring */
    public static UnaryOperator<Screen> open = IafConfigScreen::new;

    private ConfigScene() {
    }

    /** Adds the steps from tick {@code t}; returns the tick after the last one */
    static int steps(int t) {
        DevScene.at(t, mc -> scale(mc, 2));
        t = open(t + 2);
        DevScene.at(t, mc -> {
            int options = ConfigHolder.CLIENT_SPEC.values().size() + ConfigHolder.SERVER_SPEC.values().size();
            DevScene.check("settings screen shows every option", options(mc).size() == options, options(mc).size() + " of " + options);
            DevScene.shot(mc, "config_all");
        });
        DevScene.at(t += 5, mc -> list(mc).setScrollAmount(24 * 36));
        DevScene.at(t += 5, mc -> DevScene.shot(mc, "config_scrolled"));

        t = search(t, "Realistic");
        DevScene.at(t, mc -> {
            DevScene.check("search finds Realistic Chains", option(mc, "Realistic Chains") != null, options(mc).size() + " options found");
            click(mc, editor(mc, "Realistic Chains"));
            mc.setLastInputType(InputType.KEYBOARD_TAB); // the tooltip as for a player at the keyboard
        });
        DevScene.at(t += 15, mc -> {
            DevScene.check("nothing changes before Done", !IafConfig.realisticChains, IafConfig.realisticChains);
            DevScene.shot(mc, "config_search");
        });
        DevScene.at(t += 5, mc -> done(mc));
        DevScene.at(t += 5, mc -> check(mc, "a switch", "Realistic Chains", "true", IafConfig.realisticChains));

        t = search(open(t + 5), "Realistic");
        DevScene.at(t, mc -> {
            click(mc, reset(mc, "Realistic Chains"));
            mc.gui.screen().onClose();
        });
        DevScene.at(t += 5, mc -> check(mc, "Cancel keeps the value", "Realistic Chains", "true", IafConfig.realisticChains));
        t = search(open(t + 5), "Realistic");
        DevScene.at(t, mc -> {
            click(mc, reset(mc, "Realistic Chains"));
            done(mc);
        });
        DevScene.at(t += 5, mc -> check(mc, "reset", "Realistic Chains", "false", !IafConfig.realisticChains));

        t = search(open(t + 5), "Max dragon health");
        DevScene.at(t, mc -> type(mc, editor(mc, "Dragon Health"), "0"));
        DevScene.at(t += 3, mc -> {
            DevScene.check("no Done with a number out of range", !doneButton(mc).active, ((EditBox) editor(mc, "Dragon Health")).getValue());
            DevScene.shot(mc, "config_wrong_number");
            type(mc, editor(mc, "Dragon Health"), "700");
            done(mc);
        });
        DevScene.at(t += 5, mc -> check(mc, "a number", "Dragon Health", "700.0", IafConfig.dragonHealth == 700));
        t = search(open(t + 5), "Max dragon health");
        DevScene.at(t, mc -> {
            click(mc, reset(mc, "Dragon Health"));
            done(mc);
        });
        DevScene.at(t += 5, mc -> check(mc, "reset of a number", "Dragon Health", "500.0", IafConfig.dragonHealth == 500));

        // the smallest window the game lays out, and back to it while something is edited
        t = search(open(t + 5), "Dragon Attack");
        DevScene.at(t, mc -> {
            type(mc, editor(mc, "Dragon Attack Damage"), "18");
            scale(mc, 0);
        });
        DevScene.at(t += 5, mc -> {
            DevScene.check("a resized window keeps the edits", ((EditBox) editor(mc, "Dragon Attack Damage")).getValue().equals("18"), options(mc).size() + " options, screen " + mc.gui.screen().width + "x" + mc.gui.screen().height);
            for (IafConfigScreen.Option option : options(mc)) {
                List<AbstractWidget> row = option.drawn();
                if (row.get(0).getX() + row.get(0).getWidth() > row.get(1).getX()) {
                    DevScene.check("name beside its value", false, option.value.path());
                }
            }
            DevScene.shot(mc, "config_large_gui");
            mc.gui.screen().onClose();
        });
        DevScene.at(t += 5, mc -> scale(mc, 2));
        return t + 5;
    }

    private static int open(int t) {
        DevScene.at(t, mc -> mc.gui.setScreen(open.apply(null)));
        DevScene.at(t + 3, mc -> DevScene.check("the mod list opens the settings screen", mc.gui.screen() instanceof IafConfigScreen, mc.gui.screen()));
        return t + 5;
    }

    private static int search(int t, String text) {
        DevScene.at(t, mc -> type(mc, mc.gui.screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow(), text));
        return t + 3;
    }

    private static void check(Minecraft mc, String what, String option, String inFile, boolean inGame) {
        String line = "";
        try {
            line = Files.readAllLines(mc.gameDirectory.toPath().resolve("config/iceandfire-common.toml")).stream()
                .filter(l -> l.strip().startsWith("\"" + option + "\" = ")).findFirst().orElse("not there").strip();
        } catch (IOException e) {
            line = e.toString();
        }
        DevScene.check(what + ": in the game and in the file", inGame && line.endsWith("= " + inFile) && mc.gui.screen() == null, "in the game " + inGame + ", file " + line + ", screen " + mc.gui.screen());
    }

    private static IafConfigScreen.OptionList list(Minecraft mc) {
        return mc.gui.screen().children().stream().filter(IafConfigScreen.OptionList.class::isInstance).map(IafConfigScreen.OptionList.class::cast).findFirst().orElseThrow();
    }

    private static List<IafConfigScreen.Option> options(Minecraft mc) {
        return list(mc).children().stream().filter(IafConfigScreen.Option.class::isInstance).map(IafConfigScreen.Option.class::cast).toList();
    }

    private static IafConfigScreen.Option option(Minecraft mc, String name) {
        return options(mc).stream().filter(option -> option.value.path().getLast().equals(name)).findFirst().orElse(null);
    }

    private static AbstractWidget editor(Minecraft mc, String name) {
        return option(mc, name).drawn().get(1);
    }

    private static AbstractWidget reset(Minecraft mc, String name) {
        return option(mc, name).drawn().get(2);
    }

    private static Button doneButton(Minecraft mc) {
        return mc.gui.screen().children().stream().filter(w -> w instanceof Button button && button.getMessage().getString().equals(CommonComponents.GUI_DONE.getString())).map(Button.class::cast).findFirst().orElseThrow();
    }

    private static void done(Minecraft mc) {
        click(mc, doneButton(mc));
    }

    /** Through the screen, at the place where the widget is drawn */
    private static void click(Minecraft mc, AbstractWidget widget) {
        mc.setLastInputType(InputType.MOUSE); // as a real click does; 26.4 takes no click after a key without it
        double x = widget.getX() + widget.getWidth() / 2.0;
        double y = widget.getY() + widget.getHeight() / 2.0;
        MouseButtonEvent event = new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        mc.gui.screen().mouseClicked(event, false);
        if (mc.gui.screen() != null) {
            mc.gui.screen().mouseReleased(event);
        }
    }

    private static void type(Minecraft mc, AbstractWidget box, String text) {
        click(mc, box);
        ((EditBox) box).setValue("");
        for (char c : text.toCharArray()) {
            mc.gui.screen().charTyped(new CharacterEvent(c));
        }
    }

    private static void scale(Minecraft mc, int scale) {
        mc.options.guiScale().set(scale);
        mc.resizeGui();
    }
}
