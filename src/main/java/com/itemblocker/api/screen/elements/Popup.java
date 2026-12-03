package com.itemblocker.api.screen.elements;

import com.itemblocker.api.screen.util.Colors;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class Popup extends AbstractWidget {

    public static final int DEFAULT_MIN_WIDTH = 320;
    public static final int TITLE_COLOR = 0xFFFFAA00;
    public static final int TEXT_GRAY = 0xFFAAAAAA;
    public static final int TEXT_DARK_GRAY = 0xFF888888;

    private static final int SCREEN_MARGIN = 5;
    private static final int PADDING = 16;
    private static final int TOP = 8;
    private static final int BOTTOM = 8;
    private static final int TITLE_H = 14;
    private static final int LINE_H = 13;
    private static final int FOOTER_LINE_H = 12;
    private static final int SECTION_GAP = 6;
    private static final int BTN_H = 20;
    private static final int BTN_PAD = 14;
    private static final int MIN_BTN_W = 70;
    private static final int BTN_GAP = 20;

    private record TextLine(Supplier<Component> text, int color) {}

    private record PopupButton(Component label, Colors color, Runnable action, boolean closeAfter) {}

    private record KeyBinding(Predicate<KeyEvent> condition, Runnable action, boolean closeAfter) {}

    @FunctionalInterface
    public interface Body {
        void render(GuiGraphicsExtractor graphics, Font font, int x, int y, int width);
    }

    private record Layout(int screenW, int screenH,
                          int x, int y, int w, int h,
                          String title, int titleY,
                          List<String> lines, int linesY,
                          int bodyX, int bodyY, int bodyW,
                          int buttonY, int[] buttonX, int[] buttonW,
                          List<String> footer, int footerY) {}

    private final Supplier<Component> title;
    private final List<TextLine> lines;
    private final List<TextLine> footer;
    private final List<PopupButton> buttons;
    private final List<KeyBinding> keyBindings;
    private final Body body;
    private final int bodyHeight;
    private final int minWidth;
    private final boolean closeOnClickOutside;
    private final boolean closeOnEscape;

    private Popup(Builder b) {
        super(0, 0, 0, 0, Component.empty());
        this.title = b.title;
        this.lines = List.copyOf(b.lines);
        this.footer = List.copyOf(b.footer);
        this.buttons = List.copyOf(b.buttons);
        this.keyBindings = List.copyOf(b.keyBindings);
        this.body = b.body;
        this.bodyHeight = b.bodyHeight;
        this.minWidth = b.minWidth;
        this.closeOnClickOutside = b.closeOnClickOutside;
        this.closeOnEscape = b.closeOnEscape;
        this.visible = false;
    }

    public static Builder builder() {
        return new Builder();
    }


    public void show() {
        this.visible = true;
    }

    public void hide() {
        this.visible = false;
    }

    public boolean isShowing() {
        return this.visible;
    }


    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    /** Shortens text with "..." so it fits in maxWidth pixels. */
    public static String fitText(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisW = font.width(ellipsis);
        if (maxWidth <= ellipsisW) {
            return "";
        }
        String result = text;
        while (!result.isEmpty() && font.width(result) + ellipsisW > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        if (!result.isEmpty() && Character.isHighSurrogate(result.charAt(result.length() - 1))) {
            result = result.substring(0, result.length() - 1);
        }
        return result + ellipsis;
    }

    private static List<String> fitAll(Font font, List<TextLine> source, int maxWidth) {
        List<String> out = new ArrayList<>(source.size());
        for (TextLine line : source) {
            out.add(fitText(font, line.text().get().getString(), maxWidth));
        }
        return out;
    }

    private static int widest(Font font, List<String> strings) {
        int max = 0;
        for (String s : strings) {
            max = Math.max(max, font.width(s));
        }
        return max;
    }


    private Layout layout() {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        int maxContentW = Math.max(0, sw - SCREEN_MARGIN * 2 - PADDING * 2);

        String titleText = title == null ? "" : fitText(font, title.get().getString(), maxContentW);
        List<String> lineTexts = fitAll(font, lines, maxContentW);
        List<String> footerTexts = fitAll(font, footer, maxContentW);

        int n = buttons.size();
        int[] bw = new int[n];
        int buttonsTotal = 0;
        for (int i = 0; i < n; i++) {
            bw[i] = Math.max(MIN_BTN_W, font.width(buttons.get(i).label()) + BTN_PAD);
            buttonsTotal += bw[i];
        }
        if (n > 1) {
            buttonsTotal += BTN_GAP * (n - 1);
        }

        int contentW = Math.max(buttonsTotal, font.width(titleText));
        contentW = Math.max(contentW, Math.max(widest(font, lineTexts), widest(font, footerTexts)));

        int w = Math.min(Math.max(contentW + PADDING * 2, minWidth), sw - SCREEN_MARGIN * 2);

        int cy = TOP;
        int titleY = cy;
        if (!titleText.isEmpty()) {
            cy += TITLE_H;
        }
        int linesY = cy;
        cy += lineTexts.size() * LINE_H;
        if (!titleText.isEmpty() || !lineTexts.isEmpty()) {
            cy += SECTION_GAP;
        }
        int bodyY = cy;
        if (body != null) {
            cy += bodyHeight + SECTION_GAP;
        }
        int buttonY = cy;
        if (n > 0) {
            cy += BTN_H;
        }
        int footerY = cy + 8;
        if (!footerTexts.isEmpty()) {
            cy += 8 + footerTexts.size() * FOOTER_LINE_H;
        }
        cy += BOTTOM;

        int h = cy;
        int x = sw / 2 - w / 2;
        int y = sh / 2 - h / 2;

        int[] bx = new int[n];
        int cursor = x + w / 2 - buttonsTotal / 2;
        for (int i = 0; i < n; i++) {
            bx[i] = cursor;
            cursor += bw[i] + BTN_GAP;
        }

        return new Layout(sw, sh, x, y, w, h,
                titleText, y + titleY,
                lineTexts, y + linesY,
                x + 8, y + bodyY, w - 16,
                y + buttonY, bx, bw,
                footerTexts, y + footerY);
    }


    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        Font font = Minecraft.getInstance().font;
        Layout l = layout();
        int cx = l.x() + l.w() / 2;

        graphics.fill(0, 0, l.screenW(), l.screenH(), 0x88000000);

        graphics.fill(l.x(), l.y(), l.x() + l.w(), l.y() + l.h(), 0xFF222222);
        graphics.outline(l.x(), l.y(), l.w(), l.h(), 0xFFFFFFFF);

        if (!l.title().isEmpty()) {
            graphics.centeredText(font, l.title(), cx, l.titleY(), TITLE_COLOR);
        }
        for (int i = 0; i < l.lines().size(); i++) {
            graphics.centeredText(font, l.lines().get(i), cx, l.linesY() + i * LINE_H, lines.get(i).color());
        }

        if (body != null) {
            body.render(graphics, font, l.bodyX(), l.bodyY(), l.bodyW());
        }

        boolean anyHovered = false;
        for (int i = 0; i < buttons.size(); i++) {
            PopupButton button = buttons.get(i);
            boolean hovered = inside(mouseX, mouseY, l.buttonX()[i], l.buttonY(), l.buttonW()[i], BTN_H);
            anyHovered |= hovered;

            graphics.fill(l.buttonX()[i], l.buttonY(), l.buttonX()[i] + l.buttonW()[i], l.buttonY() + BTN_H,
                    button.color().color(!hovered));
            graphics.centeredText(font, button.label(), l.buttonX()[i] + l.buttonW()[i] / 2, l.buttonY() + 6, Colors.WHITE);
        }

        for (int i = 0; i < l.footer().size(); i++) {
            graphics.centeredText(font, l.footer().get(i), cx, l.footerY() + i * FOOTER_LINE_H, footer.get(i).color());
        }

        if (anyHovered) {
            graphics.requestCursor(CursorTypes.POINTING_HAND);
        }
    }


    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!this.visible) {
            return false;
        }
        if (event.input() != InputConstants.MOUSE_BUTTON_LEFT) {
            return true;
        }

        double mx = event.x();
        double my = event.y();
        Layout l = layout();

        for (int i = 0; i < buttons.size(); i++) {
            if (inside(mx, my, l.buttonX()[i], l.buttonY(), l.buttonW()[i], BTN_H)) {
                PopupButton button = buttons.get(i);
                playDownSound(Minecraft.getInstance().getSoundManager());
                if (button.closeAfter()) {
                    hide();
                }
                button.action().run();
                return true;
            }
        }

        if (closeOnClickOutside && !inside(mx, my, l.x(), l.y(), l.w(), l.h())) {
            hide();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!this.visible) {
            return false;
        }
        if (closeOnEscape && event.isEscape()) {
            hide();
            return true;
        }
        for (KeyBinding binding : keyBindings) {
            if (binding.condition().test(event)) {
                if (binding.closeAfter()) {
                    hide();
                }
                binding.action().run();
                return true;
            }
        }
        return true;
    }


    @Override
    public void handleCursor(@NonNull GuiGraphicsExtractor graphics) {
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, title == null ? Component.empty() : title.get());
    }


    public static final class Builder {
        private Supplier<Component> title = null;
        private final List<TextLine> lines = new ArrayList<>();
        private final List<TextLine> footer = new ArrayList<>();
        private final List<PopupButton> buttons = new ArrayList<>();
        private final List<KeyBinding> keyBindings = new ArrayList<>();
        private Body body = null;
        private int bodyHeight = 0;
        private int minWidth = DEFAULT_MIN_WIDTH;
        private boolean closeOnClickOutside = true;
        private boolean closeOnEscape = true;

        private Builder() {}

        public Builder title(Component title) {
            this.title = () -> title;
            return this;
        }

        public Builder title(Supplier<Component> title) {
            this.title = title;
            return this;
        }

        public Builder line(Component text) {
            return line(text, TEXT_GRAY);
        }

        public Builder line(Component text, int color) {
            this.lines.add(new TextLine(() -> text, color));
            return this;
        }

        public Builder line(Supplier<Component> text, int color) {
            this.lines.add(new TextLine(text, color));
            return this;
        }

        /** Custom content drawn between the lines and the buttons. */
        public Builder body(int height, Body body) {
            this.bodyHeight = height;
            this.body = body;
            return this;
        }

        /** Small text drawn below the buttons. */
        public Builder footer(Component text, int color) {
            this.footer.add(new TextLine(() -> text, color));
            return this;
        }

        public Builder footer(Supplier<Component> text, int color) {
            this.footer.add(new TextLine(text, color));
            return this;
        }

        /** Adds a button. The popup closes before the action runs. */
        public Builder button(Component label, Colors color, Runnable action) {
            return button(label, color, action, true);
        }

        public Builder button(Component label, Colors color, Runnable action, boolean closePopup) {
            this.buttons.add(new PopupButton(label, color, action, closePopup));
            return this;
        }

        /** Runs an action when a key matching the condition is pressed while the popup is open. Closes the popup first. */
        public Builder onKey(Predicate<KeyEvent> condition, Runnable action) {
            return onKey(condition, action, true);
        }

        public Builder onKey(Predicate<KeyEvent> condition, Runnable action, boolean closePopup) {
            this.keyBindings.add(new KeyBinding(condition, action, closePopup));
            return this;
        }

        public Builder minWidth(int minWidth) {
            this.minWidth = minWidth;
            return this;
        }

        public Builder closeOnClickOutside(boolean closeOnClickOutside) {
            this.closeOnClickOutside = closeOnClickOutside;
            return this;
        }

        public Builder closeOnEscape(boolean closeOnEscape) {
            this.closeOnEscape = closeOnEscape;
            return this;
        }

        public Popup build() {
            return new Popup(this);
        }
    }
}