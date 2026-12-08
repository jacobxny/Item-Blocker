package com.itemblocker.client.screen;

import com.itemblocker.api.enums.AlignmentMode;
import com.itemblocker.api.enums.ItemIDMode;
import com.itemblocker.api.enums.PickupMode;
import com.itemblocker.api.screen.PagedScreen;
import com.itemblocker.api.screen.elements.Page;
import com.itemblocker.client.ItemBlockerClient;
import com.itemblocker.client.config.BlockedItemsConfig;
import com.terraformersmc.modmenu.gui.ModsScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class SettingsScreen extends PagedScreen {

    private static final int GREEN = 0xFF55FF55;
    private static final int ORANGE = 0xFFFFAA00;
    private static final int RED = 0xFFFF5555;
    private static final int YELLOW = 0xFFFFFF55;

    Screen parent;

    public SettingsScreen(Screen parent) {
        this.parent = parent;
        super(Component.translatable("itemblocker.text.options_title"), parent);
    }

    @Override
    protected void registerPages() {
        addPage(createPageOne());
        addPage(createPageTwo());
    }


    private Page createPageOne() {
        return Page.builder()
                .widget(screen -> CycleButton.builder(PickupMode::getDisplayText, BlockedItemsConfig.getPickupMode())
                        .withValues(PickupMode.values())
                        .create(screen.contentLeft(), 60, 300, 20,
                                Component.translatable("itemblocker.text.pickup_mode"),
                                (button, value) -> BlockedItemsConfig.setPickupMode(value)))
                .widget(screen -> CycleButton.builder(ItemIDMode::getDisplayText, BlockedItemsConfig.getItemIdMode())
                        .withValues(ItemIDMode.values())
                        .create(screen.contentLeft(), 170, 300, 20,
                                Component.translatable("itemblocker.text.item_id_mode"),
                                (button, value) -> BlockedItemsConfig.setUseItemIds(value)))
                .render(this::renderPageOne)
                .build();
    }

    private void renderPageOne(PagedScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int x = screen.contentLeft();

        int y;
        if (ItemBlockerClient.isUsingClientMode()) {
            y = screen.textBlock(graphics, x, 90,
                    Line.of(Component.translatable("itemblocker.text.client_only"), GREEN),
                    Line.of(Component.translatable("itemblocker.text.works_on_server")),
                    Line.of(Component.translatable("itemblocker.text.automatically")),
                    Line.of(Component.translatable("itemblocker.text.briefly_show")),
                    Line.of(Component.translatable("itemblocker.text.no_server_installation"), GREEN));
        } else {
            y = screen.textBlock(graphics, x, 90,
                    Line.of(Component.translatable("itemblocker.text.server_only"), ORANGE),
                    Line.of(Component.translatable("itemblocker.text.no_pickup")),
                    Line.of(Component.translatable("itemblocker.text.cleaner_experience")),
                    Line.of(Component.translatable("itemblocker.text.server_installation"), RED),
                    Line.of(Component.translatable("itemblocker.text.wont_work"), RED));
        }
        screen.divider(graphics, y + 8);

        if (ItemBlockerClient.isUsingIDMode()) {
            y = screen.textBlock(graphics, x, 200,
                    Line.of(Component.translatable("itemblocker.text.use_item_id"), ORANGE),
                    Line.of(Component.translatable("itemblocker.text.item_show_ids")),
                    Line.of(Component.translatable("itemblocker.text.looks_like_id")));
        } else {
            y = screen.textBlock(graphics, x, 200,
                    Line.of(Component.translatable("itemblocker.text.use_item_names"), GREEN),
                    Line.of(Component.translatable("itemblocker.text.item_show_names")),
                    Line.of(Component.translatable("itemblocker.text.looks_like_name")));
        }
        screen.divider(graphics, y + 8);
        drawRestartNote(graphics, x, y + 24);
    }



    private Page createPageTwo() {
        return Page.builder()
                .widget(screen -> CycleButton.builder(AlignmentMode::getDisplayText, BlockedItemsConfig.getAlignmentMode())
                        .withValues(AlignmentMode.values())
                        .create(screen.contentLeft(), 60, 300, 20,
                                Component.literal("Alignment Mode"),
                                (button, value) -> BlockedItemsConfig.setAlignmentMode(value)))
                .render(this::renderPageTwo)
                .build();
    }

    private void renderPageTwo(PagedScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int x = screen.contentLeft();

        if (ItemBlockerClient.isCenterAligned()) {
            screen.textBlock(graphics, x, 90,
                    Line.of(Component.literal("Mode: Center Aligned"), GREEN),
                    Line.of(Component.literal("- Item widgets are aligned to the center of the screen")),
                    Line.of(Component.literal("- Default and cleanest option")));
        } else {
            screen.textBlock(graphics, x, 90,
                    Line.of(Component.literal("Mode: Left Aligned"), ORANGE),
                    Line.of(Component.literal("- Item widgets are aligned to the left of the screen")),
                    Line.of(Component.literal("- Might be slightly buggy and might not work as intended")));
        }

        screen.divider(graphics, 175);
        drawRestartNote(graphics, x, 157);
    }


    private void drawRestartNote(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.text(this.font, Component.translatable("itemblocker.text.restart_note"), x, y, YELLOW, false);
    }

    @Override
    public void onClose() {
        Screen screen = new ModsScreen(null);
        if (!ItemBlockerClient.isModMenuInstalled) {
            screen = null;
        }
        if (BlockedItemsConfig.getAlignmentMode() == AlignmentMode.LEFT_ALIGNED) {
            parent = new LeftAlignedScreen(screen);
        }
        else {
            parent = new BlockedItemsScreen(screen);
        }
        this.minecraft.gui.setScreen(parent);
    }

}