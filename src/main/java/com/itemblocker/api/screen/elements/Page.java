package com.itemblocker.api.screen.elements;

import com.itemblocker.api.screen.PagedScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;


public class Page {

    @FunctionalInterface
    public interface Renderer {
        void render(PagedScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);
    }

    private final List<Function<PagedScreen, ? extends AbstractWidget>> widgetFactories;
    private final List<Renderer> renderers;
    private final List<AbstractWidget> widgets = new ArrayList<>();

    private Page(List<Function<PagedScreen, ? extends AbstractWidget>> widgetFactories, List<Renderer> renderers) {
        this.widgetFactories = widgetFactories;
        this.renderers = renderers;
    }

    public static Builder builder() {
        return new Builder();
    }

    public void init(PagedScreen screen) {
        widgets.clear();
        for (Function<PagedScreen, ? extends AbstractWidget> factory : widgetFactories) {
            widgets.add(factory.apply(screen));
        }
    }

    public List<AbstractWidget> getWidgets() {
        return widgets;
    }

    public void render(PagedScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        for (Renderer renderer : renderers) {
            renderer.render(screen, graphics, mouseX, mouseY, delta);
        }
    }

    public static final class Builder {
        private final List<Function<PagedScreen, ? extends AbstractWidget>> widgetFactories = new ArrayList<>();
        private final List<Renderer> renderers = new ArrayList<>();

        private Builder() {}

        public Builder widget(Function<PagedScreen, ? extends AbstractWidget> factory) {
            this.widgetFactories.add(factory);
            return this;
        }

        public Builder render(Renderer renderer) {
            this.renderers.add(renderer);
            return this;
        }

        public Page build() {
            return new Page(List.copyOf(widgetFactories), List.copyOf(renderers));
        }
    }
}