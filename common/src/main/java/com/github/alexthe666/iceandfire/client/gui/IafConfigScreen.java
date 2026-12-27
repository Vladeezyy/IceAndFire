package com.github.alexthe666.iceandfire.client.gui;

import com.github.alexthe666.iceandfire.IafConfig;
import com.github.alexthe666.iceandfire.config.ConfigHolder;
import dev.vladeezyy.iceandfire.platform.ConfigSpec;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Every option of iceandfire-client.toml and iceandfire-common.toml in one list with a search box, opened from the mod
 * list (NeoForge) or Mod Menu (Fabric). Built from {@link ConfigSpec}: a new option shows up by itself. Nothing changes
 * before "Done", which writes the files and applies the values at once.
 */
public class IafConfigScreen extends Screen {
    private static final int VALUE_WIDTH = 80;
    private static final int RESET_WIDTH = 50;
    private static final int ROW_HEIGHT = 24;
    private static final int RED = 0xFFFF5555;
    private static final int WHITE = 0xFFE0E0E0;

    private final Screen parent;
    /** What was changed here, as text; kept when the window is resized */
    private final Map<ConfigSpec.ConfigValue<?>, String> edited = new HashMap<>();
    private String search = "";
    private OptionList list;
    private Button done;

    public IafConfigScreen(Screen parent) {
        super(Component.translatable("iceandfire.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.label(this.title, 7);
        EditBox box = new EditBox(this.font, this.width / 2 - 100, 20, 200, 18, Component.translatable("iceandfire.config.search"));
        box.setHint(Component.translatable("iceandfire.config.search").withStyle(ChatFormatting.DARK_GRAY));
        box.setMaxLength(50);
        box.setValue(this.search);
        box.setResponder(text -> {
            this.search = text;
            this.list.fill();
        });
        this.addRenderableWidget(box);
        this.list = this.addRenderableWidget(new OptionList(this.minecraft, this.width, this.height - 44 - 46, 44));
        boolean onServer = this.minecraft.level != null && !this.minecraft.hasSingleplayerServer();
        this.label(Component.translatable(onServer ? "iceandfire.config.on_server" : "iceandfire.config.restart").withStyle(ChatFormatting.GRAY), this.height - 41);
        this.done = this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> {
            this.save();
            this.onClose();
        }).bounds(this.width / 2 - 154, this.height - 26, 150, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).bounds(this.width / 2 + 4, this.height - 26, 150, 20).build());
        this.list.fill();
        this.updateDone();
    }

    /** A line in the middle; the widget is exactly as wide as its text (its own alignment differs between versions) */
    private void label(Component text, int y) {
        int width = this.font.width(text);
        this.addRenderableWidget(new StringWidget((this.width - width) / 2, y, width, 9, text, this.font));
    }

    private void updateDone() {
        this.done.active = this.edited.entrySet().stream().allMatch(entry -> entry.getKey().parse(entry.getValue()) != null);
    }

    private void save() {
        if (this.save(ConfigHolder.CLIENT_SPEC)) {
            IafConfig.bakeClient();
        }
        if (this.save(ConfigHolder.SERVER_SPEC)) {
            IafConfig.bakeServer();
        }
    }

    private boolean save(ConfigSpec spec) {
        boolean changed = false;
        for (ConfigSpec.ConfigValue<?> value : spec.values()) {
            String text = this.edited.get(value);
            if (text != null) {
                set(value, text);
                changed = true;
            }
        }
        if (changed) {
            spec.save();
        }
        return changed;
    }

    private static <T> void set(ConfigSpec.ConfigValue<T> value, String text) {
        T parsed = value.parse(text);
        if (parsed != null) {
            value.set(parsed);
        }
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    /** Defaults that were floats in the code (0.2F) are 0.20000000298023224 in the file: shown as 0.2 */
    private static String text(Object value) {
        return value instanceof Double number && number.floatValue() == number ? Float.toString(number.floatValue()) : String.valueOf(value);
    }

    /** "Structures-Features" and "SeaSerpents" as words */
    private static String words(String name) {
        return name.replace("-", " and ").replaceAll("(?<=[a-z])(?=[A-Z])", " ");
    }

    private static Tooltip tooltip(ConfigSpec.ConfigValue<?> value) {
        MutableComponent text = Component.literal(String.join("\n", value.comment()));
        Component range = null;
        if (value instanceof ConfigSpec.IntValue number) {
            range = number.max() == Integer.MAX_VALUE ? Component.translatable("iceandfire.config.at_least", text(number.min()))
                : Component.translatable("iceandfire.config.range", text(number.min()), text(number.max()));
        } else if (value instanceof ConfigSpec.DoubleValue number) {
            range = number.max() >= Integer.MAX_VALUE ? Component.translatable("iceandfire.config.at_least", text(number.min()))
                : Component.translatable("iceandfire.config.range", text(number.min()), text(number.max()));
        }
        if (range != null) {
            text.append("\n").append(range.copy().withStyle(ChatFormatting.GRAY));
        }
        Object standard = value.defaultValue();
        Component shown = standard instanceof Boolean on ? CommonComponents.optionStatus(on) : Component.literal(text(standard));
        return Tooltip.create(text.append("\n").append(Component.translatable("iceandfire.config.default", shown).withStyle(ChatFormatting.GRAY)));
    }

    public class OptionList extends ContainerObjectSelectionList<Row> {
        /** Every row, in the order of the files; {@link #children()} are the ones the search found */
        private final List<Row> all = new ArrayList<>();

        OptionList(Minecraft minecraft, int width, int height, int y) {
            super(minecraft, width, height, y, ROW_HEIGHT);
            this.add(ConfigHolder.CLIENT_SPEC, true);
            this.add(ConfigHolder.SERVER_SPEC, false);
        }

        private void add(ConfigSpec spec, boolean client) {
            List<String> section = null;
            Component name = null;
            for (ConfigSpec.ConfigValue<?> value : spec.values()) {
                List<String> path = value.path().subList(0, value.path().size() - 1);
                if (!path.equals(section)) {
                    section = path;
                    name = client ? Component.translatable("iceandfire.config.client") : Component.literal(String.join(": ", path.stream().map(IafConfigScreen::words).toList()));
                    this.all.add(new Heading(name));
                }
                this.all.add(new Option(value, name));
            }
        }

        void fill() {
            List<Row> shown = new ArrayList<>();
            String wanted = IafConfigScreen.this.search.strip().toLowerCase(Locale.ROOT);
            Row heading = null;
            for (Row row : this.all) {
                if (row instanceof Heading) {
                    heading = row;
                } else if (((Option) row).searched.contains(wanted)) {
                    if (heading != null) {
                        shown.add(heading);
                        heading = null;
                    }
                    shown.add(row);
                }
            }
            this.replaceEntries(shown);
            this.setScrollAmount(0);
        }

        @Override
        public int getRowWidth() {
            return Math.min(420, this.width - 30);
        }

        @Override
        protected int scrollBarX() {
            return this.getRowLeft() + this.getRowWidth() + 6;
        }
    }

    public abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
        /** Puts the widgets where the list has scrolled to */
        abstract void place(int left, int top, int width);

        public abstract List<AbstractWidget> drawn();

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            this.place(this.getContentX(), this.getContentY(), this.getContentWidth());
            for (AbstractWidget widget : this.drawn()) {
                widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }
    }

    public class Heading extends Row {
        private final StringWidget label;

        Heading(Component name) {
            Component text = name.copy().withStyle(ChatFormatting.YELLOW);
            this.label = new StringWidget(IafConfigScreen.this.font.width(text), 9, text, IafConfigScreen.this.font);
        }

        @Override
        void place(int left, int top, int width) {
            this.label.setPosition(left + (width - this.label.getWidth()) / 2, top + 8);
        }

        @Override
        public List<AbstractWidget> drawn() {
            return List.of(this.label);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(this.label);
        }
    }

    /** The name, a button (on, off) or a text box (a number), and the way back to the default */
    public class Option extends Row {
        public final ConfigSpec.ConfigValue<?> value;
        private final String searched;
        private final String name;
        private final StringWidget label;
        private final AbstractWidget editor;
        private final Button reset;

        Option(ConfigSpec.ConfigValue<?> value, Component section) {
            this.value = value;
            this.name = value.path().getLast();
            this.searched = (section.getString() + "\n" + this.name + "\n" + String.join("\n", value.comment())).toLowerCase(Locale.ROOT);
            Tooltip tooltip = tooltip(value);
            this.label = new StringWidget(1, 9, Component.literal(this.name), IafConfigScreen.this.font);
            this.label.setTooltip(tooltip);
            if (value instanceof ConfigSpec.BooleanValue) {
                this.editor = Button.builder(CommonComponents.EMPTY, button -> this.edit(this.current().equals("true") ? "false" : "true"))
                    .size(VALUE_WIDTH, 20).createNarration(text -> CommonComponents.optionNameValue(Component.literal(this.name), text.get())).build();
            } else {
                EditBox box = new EditBox(IafConfigScreen.this.font, 0, 0, VALUE_WIDTH, 18, Component.literal(this.name));
                box.setMaxLength(24);
                box.setValue(this.current());
                box.moveCursorToStart(false);
                box.setResponder(this::edit);
                this.editor = box;
            }
            this.editor.setTooltip(tooltip);
            this.reset = Button.builder(Component.translatable("controls.reset"), button -> {
                String standard = text(value.defaultValue());
                if (this.editor instanceof EditBox box) {
                    box.setValue(standard);
                } else {
                    this.edit(standard);
                }
            }).size(RESET_WIDTH, 20).createNarration(text -> Component.translatable("narrator.controls.reset", this.name)).build();
            this.refresh();
        }

        private String current() {
            String text = IafConfigScreen.this.edited.get(this.value);
            return text == null ? text(this.value.get()) : text;
        }

        private void edit(String text) {
            if (text.strip().equals(text(this.value.get()))) {
                IafConfigScreen.this.edited.remove(this.value);
            } else {
                IafConfigScreen.this.edited.put(this.value, text.strip());
            }
            this.refresh();
            IafConfigScreen.this.updateDone();
        }

        private void refresh() {
            String text = this.current();
            if (this.editor instanceof EditBox box) {
                box.setTextColor(this.value.parse(text) == null ? RED : WHITE);
            } else {
                this.editor.setMessage(CommonComponents.optionStatus(text.equals("true")));
            }
            this.reset.active = !text.equals(text(this.value.defaultValue()));
        }

        @Override
        void place(int left, int top, int width) {
            int reset = left + width - RESET_WIDTH;
            this.reset.setPosition(reset, top);
            this.editor.setPosition(reset - 5 - VALUE_WIDTH, this.editor instanceof EditBox ? top + 1 : top);
            int room = width - RESET_WIDTH - VALUE_WIDTH - 12;
            if (this.label.getWidth() == 1) {
                String shown = this.name;
                if (IafConfigScreen.this.font.width(shown) > room) {
                    shown = IafConfigScreen.this.font.plainSubstrByWidth(shown, room - IafConfigScreen.this.font.width("...")) + "...";
                }
                this.label.setMessage(Component.literal(shown));
                this.label.setWidth(IafConfigScreen.this.font.width(shown));
            }
            this.label.setPosition(left, top + 6);
        }

        @Override
        public List<AbstractWidget> drawn() {
            return List.of(this.label, this.editor, this.reset);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(this.editor, this.reset);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(this.editor, this.reset);
        }
    }
}
