package com.itemblocker.api.screen.elements;

import com.itemblocker.api.screen.GlobalScreen;
import com.itemblocker.api.screen.util.Colors;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

public class Scrollbar extends AbstractWidget {

    public static final int DEFAULT_WIDTH = 6;
    public static final int DEFAULT_ARROW_HEIGHT = 7;
    public static final int DEFAULT_MIN_THUMB_HEIGHT = 12;

    private final IntSupplier totalItems;
    private final IntSupplier visibleItems;
    private final BooleanSupplier[] disabledWhen;

    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final int arrowHeight;
    private final int minThumbHeight;

    private int scrollOffset = 0;
    private boolean draggingThumb = false;
    private int grabOffset = 0;
    private boolean canScrollUp = false;
    private boolean canScrollDown = false;

    private Scrollbar(
            IntSupplier totalItems,
            IntSupplier visibleItems,
            int x,
            int y,
            int width,
            int height,
            int arrowHeight,
            int minThumbHeight,
            BooleanSupplier... disabledWhen
    ) {
        super(x, y, width, height, Component.empty());
        this.totalItems = totalItems;
        this.visibleItems = visibleItems;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.arrowHeight = arrowHeight;
        this.minThumbHeight = minThumbHeight;
        this.disabledWhen = disabledWhen;
    }

    public static Builder builder(IntSupplier totalItems, IntSupplier visibleItems) {
        return new Builder(totalItems, visibleItems);
    }


    public int getMaxScroll() {
        return Math.max(0, totalItems.getAsInt() - visibleItems.getAsInt());
    }

    public int getScrollOffset() {
        scrollOffset = Math.clamp(scrollOffset, 0, getMaxScroll());
        return scrollOffset;
    }

    public void setScrollOffset(int offset) {
        scrollOffset = Math.clamp(offset, 0, getMaxScroll());
    }

    public void scrollBy(int amount) {
        setScrollOffset(scrollOffset + amount);
    }

    public void reset() {
        scrollOffset = 0;
        draggingThumb = false;
    }

    public boolean isVisible() {
        int visible = visibleItems.getAsInt();
        return visible > 0 && totalItems.getAsInt() > visible;
    }

    private boolean isDisabled() {
        for (BooleanSupplier disabled : disabledWhen) {
            if (disabled.getAsBoolean()) {
                return true;
            }
        }
        return false;
    }


    private int trackX1() {
        return x + width;
    }

    private int trackY0() {
        return y + arrowHeight;
    }

    private int trackHeight() {
        return Math.max(0, height - (2 * arrowHeight));
    }


    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {

    }

    private record Thumb(int y, int height) {}

    private Thumb computeThumb() {
        int total = totalItems.getAsInt();
        int visible = visibleItems.getAsInt();
        if (visible <= 0 || total <= visible) {
            return null;
        }

        int trackHeight = trackHeight();
        float visibleFraction = (float) visible / total;

        int minThumb = Math.min(minThumbHeight, trackHeight);
        int thumbHeight = Math.clamp(Math.round(trackHeight * visibleFraction), minThumb, trackHeight);

        int maxTravel = trackHeight - thumbHeight;
        int maxScroll = getMaxScroll();
        float progress = maxScroll <= 0 ? 0f : (float) getScrollOffset() / maxScroll;

        return new Thumb(trackY0() + Math.round(maxTravel * progress), thumbHeight);
    }

    private void setOffsetFromThumbY(int desiredThumbY) {
        int maxScroll = getMaxScroll();
        if (maxScroll <= 0) {
            return;
        }
        Thumb thumb = computeThumb();
        if (thumb == null) {
            return;
        }

        int maxTravel = trackHeight() - thumb.height();
        if (maxTravel <= 0) {
            scrollOffset = 0;
            return;
        }

        int relativeY = Math.clamp(desiredThumbY - trackY0(), 0, maxTravel);
        float progress = (float) relativeY / maxTravel;
        scrollOffset = Math.clamp(Math.round(progress * maxScroll), 0, maxScroll);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (!isVisible()) {
            draggingThumb = false;
            return;
        }


        int trackX0 = x;
        int trackX1 = trackX1() + 1;
        int fullY0 = y;
        int fullY1 = y + height;

        graphics.fill(trackX0, fullY0, trackX1, fullY1, 0xFF0C0C0C);

        int offset = getScrollOffset();
        canScrollUp = offset > 0;
        canScrollDown = offset < getMaxScroll();

        boolean upHovered = mouseX >= trackX0 && mouseX <= trackX1
                && mouseY >= fullY0 && mouseY <= fullY0 + arrowHeight;
        boolean downHovered = mouseX >= trackX0 && mouseX <= trackX1
                && mouseY >= fullY1 - arrowHeight && mouseY <= fullY1;

        renderArrow(graphics, trackX0, fullY0, true, canScrollUp, upHovered);
        renderArrow(graphics, trackX0, fullY1 - arrowHeight, false, canScrollDown, downHovered);

        if (upHovered) {
            graphics.requestCursor(canScrollUp ? CursorTypes.POINTING_HAND : CursorTypes.NOT_ALLOWED);
        }
        if (downHovered) {
            graphics.requestCursor(canScrollDown ? CursorTypes.POINTING_HAND : CursorTypes.NOT_ALLOWED);
        }

        Thumb thumb = computeThumb();
        if (thumb == null) {
            return;
        }

        int thumbY0 = thumb.y();
        int thumbY1 = thumbY0 + thumb.height();
        int thumbX0 = x + 1;
        int thumbX1 = trackX1();

        boolean disabled = isDisabled();
        boolean thumbHovered = mouseX >= thumbX0 && mouseX <= thumbX1
                && mouseY >= thumbY0 && mouseY <= thumbY1;

        int base = draggingThumb ? 0xFFA6A6A5 : (thumbHovered || isFocused() && !disabled ? 0xFF8A8A89 : 0xFF696868);
        int highlight = 0xA9C9C9B;
        int shadow = 0xAA3E3E3D;

        graphics.fill(thumbX0 + 1, thumbY0, thumbX1 - 1, thumbY1, base);
        graphics.fill(thumbX0 + 1, thumbY0, thumbX1 - 1, thumbY0 + 1, highlight);
        graphics.fill(thumbX0 + 1, thumbY1 - 1, thumbX1 - 1, thumbY1, shadow);

        if (thumbHovered) {
            graphics.requestCursor(disabled ? CursorTypes.NOT_ALLOWED : CursorTypes.POINTING_HAND);
        }
        if (draggingThumb) {
            graphics.requestCursor(GlobalScreen.DRAG_CURSOR);
        }

    }

    private void renderArrow(GuiGraphicsExtractor graphics, int x0, int y0, boolean pointingUp, boolean enabled, boolean hovered) {
        int color = enabled ? (hovered ? 0xFFEDEDEC : 0xFFB8B8B7) : 0xFF4F4F4E;
        int cx = x0 + width / 2;
        int arrowTop = y0 + (arrowHeight - 3) / 2;

        for (int row = 0; row < 3; row++) {
            int halfWidth = pointingUp ? row : (2 - row);
            int rowY = arrowTop + row;
            graphics.fill(cx - halfWidth, rowY, cx + halfWidth + 1, rowY + 1, color);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.input() != InputConstants.MOUSE_BUTTON_LEFT || isDisabled() || !isVisible()) {
            return false;
        }


        double mx = event.x();
        double my = event.y();
        int y1 = y + height;

        if (mx < x || mx > trackX1() || my < y || my > y1) {
            return false;
        }

        if (my <= y + arrowHeight) {
            if (canScrollUp) {
                this.playDownSound(Minecraft.getInstance().getSoundManager());
            }
            scrollBy(-1);
            return true;
        }
        if (my >= y1 - arrowHeight) {
            if (canScrollDown) {
                this.playDownSound(Minecraft.getInstance().getSoundManager());
            }
            scrollBy(1);
            return true;
        }

        Thumb thumb = computeThumb();
        if (thumb == null) {
            return false;
        }

        if (my >= thumb.y() && my <= thumb.y() + thumb.height()) {
            grabOffset = (int) my - thumb.y();
        } else {
            grabOffset = thumb.height() / 2;
            setOffsetFromThumbY((int) my - grabOffset);
        }

        draggingThumb = true;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, final double dx, final double dy) {
        if (!draggingThumb) {
            return false;
        }
        setOffsetFromThumbY((int) event.y() - grabOffset);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingThumb = false;
        return super.mouseReleased(event);
    }



    public static final class Builder {
        private final IntSupplier totalItems;
        private final IntSupplier visibleItems;
        private int x = 0;
        private int y = 0;
        private int height = 100;
        private int width = DEFAULT_WIDTH;
        private int arrowHeight = DEFAULT_ARROW_HEIGHT;
        private int minThumbHeight = DEFAULT_MIN_THUMB_HEIGHT;
        private BooleanSupplier[] disabledWhen = new BooleanSupplier[0];

        private Builder(IntSupplier totalItems, IntSupplier visibleItems) {
            this.totalItems = totalItems;
            this.visibleItems = visibleItems;
        }

        public Builder bounds(int x, int y, int height) {
            this.x = x;
            this.y = y;
            this.height = height;
            return this;
        }

        public Builder width(int width) {
            this.width = width;
            return this;
        }

        public Builder arrowHeight(int arrowHeight) {
            this.arrowHeight = arrowHeight;
            return this;
        }

        public Builder minThumbHeight(int minThumbHeight) {
            this.minThumbHeight = minThumbHeight;
            return this;
        }

        public Builder disableClicksWhen(BooleanSupplier... disabledWhen) {
            this.disabledWhen = disabledWhen;
            return this;
        }

        public Scrollbar build() {
            return new Scrollbar(
                    totalItems, visibleItems, x, y, width,
                    height, arrowHeight, minThumbHeight, disabledWhen
            );
        }
    }
}