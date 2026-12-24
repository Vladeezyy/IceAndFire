package com.github.alexthe666.iceandfire.client.gui;

import net.minecraft.client.gui.components.Renderable;
import com.github.alexthe666.iceandfire.IceAndFire;
import com.github.alexthe666.iceandfire.client.ClientProxy;
import com.github.alexthe666.iceandfire.entity.util.MyrmexHive;
import com.github.alexthe666.iceandfire.item.IafItemRegistry;
import com.github.alexthe666.iceandfire.message.MessageGetMyrmexHive;
import com.github.alexthe666.iceandfire.world.gen.WorldGenMyrmexHive;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public class GuiMyrmexAddRoom extends Screen {
    private static final ResourceLocation JUNGLE_TEXTURE = ResourceLocation.parse("iceandfire:textures/gui/myrmex_staff_jungle.png");
    private static final ResourceLocation DESERT_TEXTURE = ResourceLocation.parse("iceandfire:textures/gui/myrmex_staff_desert.png");
    private final boolean jungle;
    private final BlockPos interactPos;
    private final Direction facing;
    /** The hive the buttons were made for; its packet may come after the screen opened */
    private MyrmexHive shownHive;

    public GuiMyrmexAddRoom(ItemStack staff, BlockPos interactPos, Direction facing) {
        super(Component.translatable("myrmex_add_room"));
        this.jungle = staff.getItem() == IafItemRegistry.MYRMEX_JUNGLE_STAFF.get();
        this.interactPos = interactPos;
        this.facing = facing;
    }

    public static void onGuiClosed() {
        ClientProxy.withReferedClientHive(hive -> IceAndFire.sendMSGToServer(new MessageGetMyrmexHive(hive.toNBT())));
    }

    @Override
    protected void init() {
        super.init();
        int i = (this.width - 248) / 2;
        int j = (this.height - 166) / 2;
        this.shownHive = ClientProxy.getReferedClientHive();
        if (this.shownHive != null) {
            Player player = Minecraft.getInstance().player;
            this.addRenderableWidget(
                    Button.builder (
                            Component.translatable("myrmex.message.establishroom_food"), (p_214132_1_) -> {
                                ClientProxy.withReferedClientHive(hive -> hive.addRoomWithMessage(player, interactPos, WorldGenMyrmexHive.RoomType.FOOD));
                                onGuiClosed();
                                Minecraft.getInstance().setScreen(null);
                                })
                            .pos(i + 50, j + 35)
                            .size(150, 20)
                            .build());
            this.addRenderableWidget(
                    Button.builder(
                            Component.translatable("myrmex.message.establishroom_nursery"), (p_214132_1_) -> {
                                ClientProxy.withReferedClientHive(hive -> hive.addRoomWithMessage(player, interactPos, WorldGenMyrmexHive.RoomType.NURSERY));
                                onGuiClosed();
                                Minecraft.getInstance().setScreen(null);
                            })
                            .pos(i + 50, j + 60)
                            .size(150, 20)
                            .build());

            this.addRenderableWidget(
                    Button.builder(
                            Component.translatable("myrmex.message.establishroom_enterance_surface"), (p_214132_1_) -> {
                                ClientProxy.withReferedClientHive(hive -> hive.addEnteranceWithMessage(player, false, interactPos, facing));
                                onGuiClosed();
                                Minecraft.getInstance().setScreen(null);
                            })
                            .pos(i + 50, j + 85)
                            .size(150, 20)
                            .build());
            this.addRenderableWidget(
                    Button.builder(
                            Component.translatable("myrmex.message.establishroom_enterance_bottom"), (p_214132_1_) -> {
                                ClientProxy.withReferedClientHive(hive -> hive.addEnteranceWithMessage(player, true, interactPos, facing));
                                onGuiClosed();
                                Minecraft.getInstance().setScreen(null);
                            })
                            .pos(i + 50, j + 110)
                            .size(150, 20)
                            .build());
            this.addRenderableWidget(
                    Button.builder(Component.translatable("myrmex.message.establishroom_misc"), (p_214132_1_) -> {
                        ClientProxy.withReferedClientHive(hive -> hive.addRoomWithMessage(player, interactPos, WorldGenMyrmexHive.RoomType.EMPTY));
                        onGuiClosed();
                        Minecraft.getInstance().setScreen(null);
                    })
                            .pos(i + 50, j + 135)
                            .size(150, 20)
                            .build());
        }
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics ms, int mouseX, int mouseY, float partialTicks) {
        super.renderBackground(ms, mouseX, mouseY, partialTicks);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        this.minecraft.getTextureManager().bindForSetup(jungle ? JUNGLE_TEXTURE : DESERT_TEXTURE);
        int i = (this.width - 248) / 2;
        int j = (this.height - 166) / 2;
        ms.blit(jungle ? JUNGLE_TEXTURE : DESERT_TEXTURE, i, j, 0, 0, 248, 166);
    }

    @Override
    public void render(@NotNull GuiGraphics ms, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(ms, mouseX, mouseY, partialTicks);
        // the original built the buttons anew every frame and never drew them (addWidget)
        if (this.shownHive != ClientProxy.getReferedClientHive()) {
            this.rebuildWidgets();
        }
        int i = (this.width - 248) / 2 + 10;
        int j = (this.height - 166) / 2 + 8;
        // Screen#render would draw the background a second time (and blur twice, which throws in 1.21)
        for (Renderable renderable : this.renderables) {
            renderable.render(ms, mouseX, mouseY, partialTicks);
        }
        int color = this.jungle ? 0X35EA15 : 0XFFBF00;
        if (ClientProxy.getReferedClientHive() != null) {
            if (!ClientProxy.getReferedClientHive().colonyName.isEmpty()) {
                String title = I18n.get("myrmex.message.colony_named", ClientProxy.getReferedClientHive().colonyName);
                this.minecraft.font.drawInBatch(title, i + 40 - title.length() / 2, j - 3, color,false, ms.pose().last().pose(), ms.bufferSource(), Font.DisplayMode.NORMAL, 0, 15728880);
            } else {
                this.minecraft.font.drawInBatch(I18n.get("myrmex.message.colony"), i + 80, j - 3, color, false, ms.pose().last().pose(), ms.bufferSource(), Font.DisplayMode.NORMAL, 0, 15728880);
            }
            this.minecraft.font.drawInBatch(I18n.get("myrmex.message.create_new_room", interactPos.getX(), interactPos.getY(), interactPos.getZ()), i + 30, j + 6, color, false, ms.pose().last().pose(), ms.bufferSource(), Font.DisplayMode.NORMAL, 0, 15728880);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

}
