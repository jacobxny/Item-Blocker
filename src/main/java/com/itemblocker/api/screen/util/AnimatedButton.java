package com.itemblocker.api.screen.util;

import com.itemblocker.api.screen.AbstractItemWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.NonNull;

import java.util.function.BooleanSupplier;

public class AnimatedButton extends AbstractWidget {

    public Identifier texture;
    public int x;
    public int y;
    public final int width;
    public final int height;
    public boolean hasBackground;
    public OnPress onPress;
    private final BooleanSupplier[] disabledWhen;
    private long lastButtonFrameTimeNanos = -1;
    private float buttonHoverProgress = 0f;
    private static final float BUTTON_HOVER_SCALE = 1.18f;
    private static final float BUTTON_HOVER_ANIM_SPEED = 14f;

    private AnimatedButton(
            Identifier texture,
            int x,
            int y,
            int width,
            int height,
            boolean hasBackground,
            OnPress onPress,
            BooleanSupplier... disabledWhen
    ) {
        super(x, y, width, height, Component.empty());
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.texture = texture;
        this.hasBackground = hasBackground;
        this.onPress = onPress;
        this.disabledWhen = disabledWhen;
    }

    public static AnimatedButton.Builder builder(MutableComponent buttonLabel, OnPress onPress) {
        return new AnimatedButton.Builder(buttonLabel, onPress);
    }



    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        this.handleCursor(graphics);
        boolean hovering = isHovered();
        long now = System.nanoTime();
        float deltaSeconds = lastButtonFrameTimeNanos < 0 ? 0f : (now - lastButtonFrameTimeNanos) / 1_000_000_000f;
        lastButtonFrameTimeNanos = now;
        buttonHoverProgress = AbstractItemWidget.approach(buttonHoverProgress, hovering ? 1f : 0f, BUTTON_HOVER_ANIM_SPEED, deltaSeconds);
        if (hasBackground) {
            if (buttonHoverProgress > 0.01f) {
                int alpha = Math.round(0x66 * buttonHoverProgress) << 24 | 0xFFFFFF;
                graphics.fill(x, y, x + 16, y + 16, alpha);
            }
        }


        float scale = 1f + (BUTTON_HOVER_SCALE - 1f) * buttonHoverProgress;
        float centerX = x + 8f;
        float centerY = y + 8f;

        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(centerX, centerY);
        pose.scale(scale, scale);
        pose.translate(-centerX, -centerY);

        /*
            Match texture proportion, 16 x 16 textures must use a 16 width and 16 height
        */
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, width, height, width, height);

        pose.popMatrix();
    }



    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return !isDisabled() && super.isMouseOver(mouseX, mouseY);
    }

    @Override
    public void handleCursor(@NonNull GuiGraphicsExtractor graphics) {
        if (!isDisabled()) {
            super.handleCursor(graphics);
        }
    }

    @Override
    public void onClick(@NonNull MouseButtonEvent event, boolean doubleClick) {
        if (isDisabled()) {
            return;
        }
        this.onPress.onPress(this);
    }

    private boolean isDisabled() {
        for (BooleanSupplier disabled : disabledWhen) {
            if (disabled.getAsBoolean()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isHovered() {
        if (isDisabled()) {
            return false;
        }
        return super.isHovered();
    }


    public static final class Builder {
        private final MutableComponent buttonLabel;
        private int x = 0;
        private int y = 0;
        private Identifier texture = null;
        private final OnPress press;
        private BooleanSupplier[] disabledWhen = new BooleanSupplier[0];
        private boolean hasBackground = false;

        private Builder(MutableComponent buttonLabel, OnPress press) {
            this.buttonLabel = buttonLabel;
            this.press = press;
        }

        public AnimatedButton.Builder bounds(int x, int y) {
            this.x = x;
            this.y = y;
            return this;
        }

        public AnimatedButton.Builder texture(Identifier texture) {
            this.texture = texture;
            return this;
        }

        public AnimatedButton.Builder hasBackground(boolean hasBackground) {
            this.hasBackground = hasBackground;
            return this;
        }

        public AnimatedButton.Builder disableClicksWhen(BooleanSupplier... disabledWhen) {
            this.disabledWhen = disabledWhen;
            return this;
        }


        public AnimatedButton build() {
            AnimatedButton button = new AnimatedButton(texture, x, y, 16, 16, hasBackground, press, disabledWhen);
            button.setTooltip(Tooltip.create(buttonLabel));
            return button;
        }
    }

    @FunctionalInterface
    public interface OnPress {
        void onPress(AnimatedButton button);
    }

}

