package com.itemblocker.api.screen.elements;

import com.itemblocker.api.screen.PagedScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * One page of a {@link PagedScreen}: a set of widgets plus optional custom drawing (text, dividers, ...).
 * <p>
 * Widgets are created through factories, so they are rebuilt with the correct positions every time the
 * screen is initialised (e.g. after a window resize). The screen only keeps the current page's widgets
 * on screen, so there is nothing to add, remove or enable by hand.
 */
public class Page {

    @FunctionalInterface
    public interface Renderer {
        void render(PagedScreen screen, GuiGraphicsExtractor graphics);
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

    /** Called by the screen whenever it is (re)initialised. */
    public void init(PagedScreen screen) {
        widgets.clear();
        for (Function<PagedScreen, ? extends AbstractWidget> factory : widgetFactories) {
            widgets.add(factory.apply(screen));
        }
    }

    public List<AbstractWidget> getWidgets() {
        return widgets;
    }

    public void render(PagedScreen screen, GuiGraphicsExtractor graphics) {
        for (Renderer renderer : renderers) {
            renderer.render(screen, graphics);
        }
    }

    public static final class Builder {
        private final List<Function<PagedScreen, ? extends AbstractWidget>> widgetFactories = new ArrayList<>();
        private final List<Renderer> renderers = new ArrayList<>();

        private Builder() {}

        /** Adds a widget to the page. The factory runs on every screen init, so it can use the screen's width/height. */
        public Builder widget(Function<PagedScreen, ? extends AbstractWidget> factory) {
            this.widgetFactories.add(factory);
            return this;
        }

        /** Adds custom drawing for the page (text, dividers, ...). Renderers run in the order they were added. */
        public Builder render(Renderer renderer) {
            this.renderers.add(renderer);
            return this;
        }

        public Page build() {
            return new Page(List.copyOf(widgetFactories), List.copyOf(renderers));
        }
    }
}