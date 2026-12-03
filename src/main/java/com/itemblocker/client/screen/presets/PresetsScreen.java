package com.itemblocker.client.screen.presets;

import com.itemblocker.api.PresetSharing;
import com.itemblocker.api.screen.elements.Popup;
import com.itemblocker.api.screen.util.Colors;
import com.itemblocker.api.screen.GlobalScreen;
import com.itemblocker.client.config.PresetsConfig;
import com.itemblocker.api.logging.Loggers;
import com.itemblocker.client.screen.presets.edit.EditPresetScreen;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;

public class PresetsScreen extends GlobalScreen {

    private static final int SCREEN_MARGIN = 5;

    private static final int TOP_BTN_PAD = 16;
    private static final int TOP_BTN_GAP = 5;

    private static final int LIST_TOP = 60;
    private static final int ROW_H = 30;
    private static final int BTN_H = 20;
    private static final int LIST_MIN_W = 320;
    private static final int LIST_NAME_PAD_LEFT = 10;
    private static final int LIST_PAD_RIGHT = 11;
    private static final int LIST_MIN_NAME_AREA = 150;
    private static final int ROW_BTN_GAP = 5;
    private static final int ROW_BTN_PAD = 4;

    private static final int NAME_CAP_W = 150;
    private static final int CODE_BOX_H = 22;

    private List<PresetEntry> presetsList;
    private int scrollOffset = 0;
    private boolean isShiftDown = false;

    private Popup exportPopup;
    private String exportCode = "";
    private String exportPresetName = "";

    private Popup deletePopup;
    private String fullPresetName = "";

    public PresetsScreen(Screen parent) {
        super(Component.translatable("itemblocker.text.manage_presets"), parent);

    }

    private void copyExportCode() {
        this.addToast(Component.translatable("itemblocker.text.copied"), Component.translatable("itemblocker.text.copied_code"));
        this.minecraft.keyboardHandler.setClipboard(exportCode);
        Loggers.PRESETS_LOGGER.info("Copied preset code to clipboard");
    }

    private void confirmDelete() {
        PresetsConfig.deletePreset(fullPresetName);
        Loggers.PRESETS_LOGGER.info("Deleted preset: {}", fullPresetName);
        this.refreshList();
    }

    private boolean isPopupShowing() {
        return exportPopup.isShowing() || deletePopup.isShowing();
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private String fitText(String text, int maxWidth) {
        return Popup.fitText(this.font, text, maxWidth);
    }

    private void drawButton(GuiGraphicsExtractor graphics, int x, int y, int w, Component label, int fillColor) {
        graphics.fill(x, y, x + w, y + BTN_H, fillColor);
        graphics.centeredText(this.font, label, x + w / 2, y + 6, Colors.WHITE);
    }


    private record ListLayout(int left, int width,
                              int nameX, int nameMaxW,
                              int applyX, int applyW, Component applyText,
                              int exportX, int exportW, Component exportText,
                              int editX, int editW, Component editText,
                              int deleteX, int deleteW, Component deleteText) {}

    private ListLayout computeListLayout() {
        Component applyText = Component.translatable("itemblocker.text.apply");
        Component exportText = Component.translatable("itemblocker.text.export");
        Component editText = Component.translatable("itemblocker.text.edit");
        Component deleteText = Component.literal("🗑");

        int applyW = Math.max(38, this.font.width(applyText) + ROW_BTN_PAD);
        int exportW = Math.max(38, this.font.width(exportText) + ROW_BTN_PAD);
        int editW = Math.max(30, this.font.width(editText) + ROW_BTN_PAD);
        int deleteW = Math.max(28, this.font.width(deleteText) + ROW_BTN_PAD);
        int buttonsW = applyW + exportW + editW + deleteW + ROW_BTN_GAP * 3;

        int listW = Math.max(LIST_MIN_W, LIST_NAME_PAD_LEFT + LIST_MIN_NAME_AREA + ROW_BTN_GAP + buttonsW - ROW_BTN_GAP + LIST_PAD_RIGHT);
        listW = Math.min(listW, this.width - SCREEN_MARGIN * 2);

        int left = this.width / 2 - listW / 2 + 5;
        left = Math.clamp(left, SCREEN_MARGIN, this.width - listW - SCREEN_MARGIN);
        int right = left + listW;

        int deleteX = right - LIST_PAD_RIGHT - deleteW;
        int editX = deleteX - ROW_BTN_GAP - editW;
        int exportX = editX - ROW_BTN_GAP - exportW;
        int applyX = exportX - ROW_BTN_GAP - applyW;

        int nameX = left + LIST_NAME_PAD_LEFT;
        int nameMaxW = Math.max(0, applyX - ROW_BTN_GAP - nameX);

        return new ListLayout(left, listW, nameX, nameMaxW,
                applyX, applyW, applyText,
                exportX, exportW, exportText,
                editX, editW, editText,
                deleteX, deleteW, deleteText);
    }


    @Override
    protected void init() {

        PresetsConfig.load();

        Component createText = Component.translatable("itemblocker.text.create_preset");
        Component importText = Component.translatable("itemblocker.text.import_preset");
        Component backText = Component.translatable("gui.back");

        int createW = Math.max(105, this.font.width(createText) + TOP_BTN_PAD);
        int importW = Math.max(100, this.font.width(importText) + TOP_BTN_PAD);
        int topStartX = this.width / 2 - (createW + TOP_BTN_GAP + importW) / 2;

        Button createButton = Button.builder(createText, button -> {
                    this.minecraft.gui.setScreen(new CreatePresetScreen(this));
                })
                .createNarration(narration -> Component.translatable("itemblocker.text.create_preset"))
                .bounds(topStartX, 30, createW, 20)
                .build();
        this.addRenderableWidget(createButton);

        Button importButton = Button.builder(importText, button -> {
                    this.minecraft.gui.setScreen(new ImportPresetScreen(this));
                })
                .createNarration(narration -> Component.translatable("itemblocker.text.import_preset"))
                .bounds(topStartX + createW + TOP_BTN_GAP, 30, importW, 20)
                .build();
        this.addRenderableWidget(importButton);

        int backW = Math.max(200, this.font.width(backText) + TOP_BTN_PAD);
        Button backButton = Button.builder(backText, button -> {
                    this.onClose();
                })
                .createNarration(narration -> Component.translatable("gui.back"))
                .bounds(this.width / 2 - backW / 2, this.height - 30, backW, 20)
                .build();
        this.addRenderableWidget(backButton);

        this.exportPopup = Popup.builder()
                .title(() -> Component.translatable("itemblocker.text.export_preset", this.fitText(exportPresetName, NAME_CAP_W)))
                .line(Component.translatable("itemblocker.text.press_copy_key"), Popup.TEXT_GRAY)
                .body(CODE_BOX_H, (graphics, font, x, y, w) -> {
                    graphics.fill(x, y, x + w, y + CODE_BOX_H, 0xFF111111);
                    graphics.text(font, Popup.fitText(font, exportCode, w - 8), x + 4, y + 7, 0xFF55FF55, false);
                })
                .button(Component.translatable("itemblocker.text.copy"), Colors.ORANGE, this::copyExportCode)
                .button(Component.translatable("itemblocker.text.close"), Colors.RED, () -> {})
                .footer(Component.translatable("itemblocker.text.share_code"), Popup.TEXT_DARK_GRAY)
                .footer(Component.translatable("itemblocker.text.other_player_info"), Popup.TEXT_DARK_GRAY)
                .onKey(KeyEvent::isCopy, this::copyExportCode, false)
                .build();

        this.addRenderableWidget(exportPopup);

        this.deletePopup = Popup.builder()
                .title(() -> Component.translatable("itemblocker.text.confirm_delete", fullPresetName))
                .line(Component.translatable("itemblocker.text.permanently_remove"), Popup.TEXT_GRAY)
                .line(Component.translatable("itemblocker.text.shift_click"), Popup.TEXT_DARK_GRAY)
                .button(Component.translatable("itemblocker.text.confirm"), Colors.GREEN, this::confirmDelete)
                .button(Component.translatable("itemblocker.text.close"), Colors.RED, () -> {})
                .onKey(KeyEvent::isConfirmation, this::confirmDelete)
                .build();

        this.addRenderableWidget(deletePopup);

        this.refreshList();
    }

    private void refreshList() {
        this.presetsList = new ArrayList<>();
        for (String presetName : PresetsConfig.getPresetNames()) {
            this.presetsList.add(new PresetEntry(presetName));
        }
    }


    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);

        isShiftDown = minecraft.hasShiftDown();

        int listY = LIST_TOP;
        int listHeight = this.height - 100;
        ListLayout l = computeListLayout();

        graphics.text(this.font, Component.translatable("itemblocker.text.your_presets"), l.left() + 5, listY - 9, Colors.WHITE, false);

        graphics.fill(l.left(), listY, l.left() + l.width(), listY + listHeight, 0x80000000);

        if (presetsList.isEmpty()) {
            graphics.centeredText(
                    this.font,
                    Component.translatable("itemblocker.text.no_presets"),
                    this.width / 2,
                    listY + listHeight / 2,
                    0xFF888888
            );
        } else {
            int mouseX = graphics.mouseX();
            int mouseY = graphics.mouseY();
            this.renderButtons(graphics, l, listY, listHeight, mouseX, mouseY);
        }
        this.exportPopup.extractRenderState(graphics);
        this.deletePopup.extractRenderState(graphics);
    }

    private void renderButtons(GuiGraphicsExtractor graphics, ListLayout l, int listY, int listHeight, int mouseX, int mouseY) {
        int yOffset = listY + 5;
        int itemsPerPage = (listHeight - 10) / ROW_H;
        boolean blocked = isPopupShowing();

        for (int i = scrollOffset; i < presetsList.size() && i < scrollOffset + itemsPerPage; i++) {
            PresetEntry entry = presetsList.get(i);

            graphics.text(this.font, fitText(entry.name, l.nameMaxW()), l.nameX(), yOffset + 2, Colors.WHITE, false);

            int itemCount = PresetsConfig.getPreset(entry.name).size();
            String countText = fitText(Component.translatable("itemblocker.text.item_count", itemCount).getString(), l.nameMaxW());
            graphics.text(this.font, countText, l.nameX(), yOffset + 14, 0xFFAAAAAA, false);

            boolean applyHovered = !blocked && inside(mouseX, mouseY, l.applyX(), yOffset, l.applyW(), BTN_H);
            drawButton(graphics, l.applyX(), yOffset, l.applyW(), l.applyText(),
                    applyHovered ? Colors.GREEN.color(false) : Colors.GREEN.color(true));

            boolean exportHovered = !blocked && inside(mouseX, mouseY, l.exportX(), yOffset, l.exportW(), BTN_H);
            drawButton(graphics, l.exportX(), yOffset, l.exportW(), l.exportText(),
                    exportHovered ? Colors.ORANGE.color(false) : Colors.ORANGE.color(true));

            boolean editHovered = !blocked && inside(mouseX, mouseY, l.editX(), yOffset, l.editW(), BTN_H);
            drawButton(graphics, l.editX(), yOffset, l.editW(), l.editText(),
                    editHovered ? Colors.BLUE.color(false) : Colors.BLUE.color(true));

            boolean deleteHovered = !blocked && inside(mouseX, mouseY, l.deleteX(), yOffset, l.deleteW(), BTN_H);
            drawButton(graphics, l.deleteX(), yOffset, l.deleteW(), l.deleteText(),
                    deleteHovered ? Colors.RED.color(false) : Colors.RED.color(true));

            yOffset += ROW_H;
            if (applyHovered || exportHovered || editHovered || deleteHovered) {
                graphics.requestCursor(CursorTypes.POINTING_HAND);
            }
        }
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent click, boolean doubleClick) {
        if (deletePopup.mouseClicked(click, doubleClick) || exportPopup.mouseClicked(click, doubleClick)) {
            return true;
        }
        double mx = click.x();
        double my = click.y();

        int listHeight = this.height - 100;
        int yOffset = LIST_TOP + 5;
        int itemsPerPage = (listHeight - 10) / ROW_H;
        ListLayout l = computeListLayout();

        for (int i = scrollOffset; i < presetsList.size() && i < scrollOffset + itemsPerPage; i++) {
            PresetEntry entry = presetsList.get(i);

            if (inside(mx, my, l.applyX(), yOffset, l.applyW(), BTN_H)) {
                String toastTest;
                if (isShiftDown) {
                    PresetsConfig.applyPreset(entry.name, false);
                    toastTest = "itemblocker.text.apply_no_clear";
                }
                else {
                    PresetsConfig.applyPreset(entry.name, true);
                    toastTest = "itemblocker.text.apply_clear";
                }
                this.addToast(Component.translatable(toastTest), Component.translatable("itemblocker.text.applied", Component.literal(entry.name).withStyle(ChatFormatting.YELLOW)));
                this.playClickSound();
                Loggers.PRESETS_LOGGER.info("Applied preset: {}", entry.name);
            }

            if (inside(mx, my, l.exportX(), yOffset, l.exportW(), BTN_H)) {
                exportPresetName = entry.name;
                exportCode = PresetSharing.exportPreset(entry.name).exportCode();
                exportPopup.show();
                this.playClickSound();
                Loggers.PRESETS_LOGGER.info("Exporting preset: {}", entry.name);
            }

            if (inside(mx, my, l.editX(), yOffset, l.editW(), BTN_H)) {
                this.playClickSound();
                this.minecraft.gui.setScreen(new EditPresetScreen(this, entry.name));
            }

            if (inside(mx, my, l.deleteX(), yOffset, l.deleteW(), BTN_H)) {
                if (isShiftDown) {
                    Loggers.PRESETS_LOGGER.info("Deleted preset: {}", entry.name);
                    PresetsConfig.deletePreset(entry.name);
                }
                else {
                    fullPresetName = entry.name;
                    deletePopup.show();
                }
                this.refreshList();
                this.playClickSound();
            }

            yOffset += ROW_H;
        }

        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (exportPopup.keyPressed(event) || deletePopup.keyPressed(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int listHeight = this.height - 100;

        if (!isPopupShowing() && mouseY >= LIST_TOP && mouseY <= LIST_TOP + listHeight) {
            int itemsPerPage = (listHeight - 10) / ROW_H;
            int maxScroll = Math.max(0, presetsList.size() - itemsPerPage);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) verticalAmount));
        }

        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }


    private record PresetEntry(String name) {
    }
}