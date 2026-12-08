package com.itemblocker.api.screen;

import com.itemblocker.api.screen.elements.Page;
import com.itemblocker.api.screen.util.Colors;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;

public abstract class PagedScreen extends GlobalScreen {

    public static final int CONTENT_WIDTH = 300;
    public static final int TITLE_GAP = 15;
    public static final int LINE_HEIGHT = 12;

    private final List<Page> pages = new ArrayList<>();
    private final List<AbstractWidget> activeWidgets = new ArrayList<>();
    private int pageIndex = 0;

    private Button previousButton;
    private Button nextButton;

    protected PagedScreen(Component title, Screen parent) {
        super(title, parent);
    }

    protected abstract void registerPages();

    protected final void addPage(Page page) {
        pages.add(page);
    }

    public int getPageIndex() {
        return pageIndex;
    }

    public int getPageCount() {
        return pages.size();
    }

    public void nextPage() {
        setPage(pageIndex + 1);
    }

    public void previousPage() {
        setPage(pageIndex - 1);
    }

    /** Switches to a page: the old page's widgets are removed and the new page's widgets added, once. */
    public void setPage(int index) {
        if (pages.isEmpty()) {
            return;
        }
        for (AbstractWidget widget : activeWidgets) {
            this.removeWidget(widget);
        }
        activeWidgets.clear();

        pageIndex = Math.clamp(index, 0, pages.size() - 1);
        for (AbstractWidget widget : pages.get(pageIndex).getWidgets()) {
            this.addRenderableWidget(widget);
            activeWidgets.add(widget);
        }
        updateNavigationButtons();
    }

    private void updateNavigationButtons() {
        boolean hasPrevious = pageIndex > 0;
        boolean hasNext = pageIndex < pages.size() - 1;
        previousButton.setVisible(hasPrevious);
        previousButton.active = hasPrevious;
        nextButton.setVisible(hasNext);
        nextButton.active = hasNext;
    }


    @Override
    protected void init() {
        pages.clear();
        activeWidgets.clear();
        registerPages();

        Button doneButton = Button.builder(Component.translatable("gui.back"), button -> this.onClose())
                .bounds(this.width / 2 - 75, this.height - 30, 150, 20)
                .build();
        this.addRenderableWidget(doneButton);

        previousButton = Button.builder(Component.literal("<"), button -> this.previousPage())
                .bounds(this.width / 2 - 110, this.height - 30, 30, 20)
                .build();
        nextButton = Button.builder(Component.literal(">"), button -> this.nextPage())
                .bounds(this.width / 2 + 80, this.height - 30, 30, 20)
                .build();
        this.addRenderableWidget(previousButton);
        this.addRenderableWidget(nextButton);

        for (Page page : pages) {
            page.init(this);
        }
        setPage(pageIndex);
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (!pages.isEmpty()) {
            pages.get(pageIndex).render(this, graphics);
        }
    }


    /** Left edge of the centred content column. */
    public int contentLeft() {
        return this.width / 2 - CONTENT_WIDTH / 2;
    }

    /** One line of text with a colour. */
    public record Line(Component text, int color) {
        public static Line of(Component text) {
            return new Line(text, Colors.WHITE);
        }

        public static Line of(Component text, int color) {
            return new Line(text, color);
        }
    }

    public int textBlock(GuiGraphicsExtractor graphics, int x, int y, Line heading, Line... lines) {
        graphics.text(this.font, heading.text(), x, y, heading.color(), false);
        y += TITLE_GAP;
        for (Line line : lines) {
            graphics.text(this.font, line.text(), x, y, line.color(), false);
            y += LINE_HEIGHT;
        }
        return y;
    }

    public void divider(GuiGraphicsExtractor graphics, int y) {
        graphics.fill(this.width / 2 - CONTENT_WIDTH / 2, y, this.width / 2 + CONTENT_WIDTH / 2, y + 1, 0x80FFFFFF);
    }
}