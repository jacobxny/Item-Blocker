package com.itemblocker.api.screen;

import com.itemblocker.api.RegistryUtils;
import com.itemblocker.api.enums.ItemIDMode;
import com.itemblocker.api.item.ItemUtil;
import com.itemblocker.api.logging.Loggers;
import com.itemblocker.api.records.ItemEntry;
import com.itemblocker.api.screen.elements.AnimatedButton;
import com.itemblocker.api.screen.elements.Scrollbar;
import com.itemblocker.api.screen.util.Colors;
import com.itemblocker.client.ItemBlockerClient;
import com.itemblocker.client.config.BlockedItemsConfig;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.function.Predicate;

public abstract class AbstractItemWidget extends GlobalScreen  {

    private static final Identifier MISSING_TEXTURE = Identifier.withDefaultNamespace("textures/item/barrier.png");
    private final Identifier SEARCH_TEXTURE = Identifier.fromNamespaceAndPath(ItemBlockerClient.MOD_ID, "textures/gui/search.png");
    private final Identifier TICK_TEXTURE = Identifier.fromNamespaceAndPath(ItemBlockerClient.MOD_ID, "textures/gui/tick.png");
    private final Identifier GREEN_TICK_TEXTURE = Identifier.fromNamespaceAndPath(ItemBlockerClient.MOD_ID, "textures/gui/green_tick.png");

    public static boolean isDragging = false;
    private static boolean isDirty = false;
    public final WidgetGraphics widgetGraphics;
    private static int keyCount = 0;
    public Button addButton;
    public AnimatedButton searchButton;
    public Button doneButton;
    public Scrollbar scrollbar;
    public int itemsPerPage;
    public int maxScroll;

    public static boolean searching = false;

    private static final Map<String, Float> shakeTimers = new HashMap<>();
    public static final List<ItemEntry> allItems = new ArrayList<>();
    public List<ItemEntry> storedItems = new ArrayList<>();
    private final List<ItemEntry> filteredItems = new ArrayList<>();
    public static  String editBoxQuery = "";
    private static String draggedItemId = null;
    private int dragOriginX, dragOriginY;
    public EditBox inputField;
    private int dragGrabOffsetX, dragGrabOffsetY;
    private float dragCurrentX, dragCurrentY;
    protected static boolean springingBack = false;

    private float dragVelX = 0f, dragVelY = 0f;
    private static final float SPRING_STIFFNESS = 220f;
    private static final float SPRING_DAMPING = 18f;
    private static final float SPRING_SNAP_THRESHOLD = 0.35f;
    private static final float SPRING_VEL_THRESHOLD = 4f;

    private float dragTiltAngle = 0f;
    private float lastDragMouseX = 0f;
    private long lastDragNanoTime = 0L;
    private static final float TILT_MAX_DEGREES = 18f;
    private static final float TILT_VELOCITY_SCALE = 0.45f;
    private static final float TILT_RESPONSIVENESS = 22f;

    private long lastRenderNanoTime = 0L;


    protected abstract int getListY();

    protected abstract int getListHeight();

    protected abstract int getListX();

    protected abstract int getListWidth();

    protected abstract String getEmptyListText();

    protected abstract boolean isItemSelected(String itemId);

    protected AbstractItemWidget(Component title, Screen parent) {
        super(title, parent);
        this.widgetGraphics = new WidgetGraphics();
    }

    @Override
    protected void init() {
        if (!RegistryUtils.isRegistryLoaded) {
            populateItems();
        }
        addButton = Button.builder(Component.translatable("itemblocker.text.add_item"), button -> checkItemId())
                .bounds(this.width / 2 - 100, 65, 200, 20)
                .build();

        this.addRenderableWidget(addButton);

        doneButton = Button.builder(Component.translatable("gui.done"), button -> this.onClose())
                .bounds(this.width / 2 - 100, this.height - 30, 200, 20)
                .build();


        this.addRenderableWidget(doneButton);

        this.inputField = new EditBox(
                this.font,
                this.width / 2 - 100,
                40,
                200,
                20,
                Component.translatable("itemblocker.text.item_id")
        );
        int searchX = inputField.getRight() + 7;
        int searchY = inputField.getY() + 2;
        searchButton = AnimatedButton.builder(Component.translatable("itemblocker.text.search"), button -> {
                    searching = !searching;
                    this.refreshResults();
                    if (ItemBlockerClient.isDev) {
                        Loggers.CLIENT_LOGGER.info("Searching = {}", searching);
                    }
                })
                .bounds(searchX, searchY)
                .hasBackground(false)
                .texture(SEARCH_TEXTURE)
                .disableClicksWhen(() -> isDragging, () -> springingBack)
                .build();
        this.addRenderableWidget(searchButton);

        int previousScroll = this.scrollbar == null ? 0 : this.scrollbar.getScrollOffset();
        this.scrollbar = Scrollbar.builder(() -> this.getActiveList().size(), () -> this.itemsPerPage)
                .bounds(this.getListX() + this.getListWidth() + 7, this.getListY(), this.getListHeight())
                .disableClicksWhen(() -> isDragging, () -> springingBack)
                .build();
        this.scrollbar.setScrollOffset(previousScroll);
        this.addRenderableWidget(scrollbar);

        this.addRenderableWidget(inputField);
        this.setInitialFocus(inputField);
        this.inputField.setMaxLength(256);
        this.inputField.setHint(Component.literal("minecraft:rotten_flesh"));
        this.inputField.setResponder(text -> {
            editBoxQuery = text;
            this.refreshResults();
        });
        this.refreshResults();
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        this.itemsPerPage = (this.getListHeight() - 10) / 22;
        this.maxScroll = this.scrollbar.getMaxScroll();

        this.renderWidget(graphics, mouseX, mouseY);
    }


    protected void renderWidget(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int listY = this.getListY();
        int listHeight = this.getListHeight();
        List<ItemEntry> itemEntries = this.getActiveList();
        int scrollOffset = this.scrollbar.getScrollOffset();

        long now = System.nanoTime();
        float deltaSeconds = lastRenderNanoTime == 0L ? 0f : (now - lastRenderNanoTime) / 1_000_000_000f;
        deltaSeconds = Math.min(deltaSeconds, 0.05f);
        lastRenderNanoTime = now;

        int x0 = this.getListX();
        int x1 = this.getListWidth();

        Component header = searching
                ? Component.translatable("itemblocker.text.items", itemEntries.size())
                : Component.translatable("itemblocker.text.blocked_items", itemEntries.size());
        graphics.text(this.font, header, x0 + 10, listY - 8, Colors.WHITE, false);

        graphics.fill(x0, listY, x0 + x1, listY + listHeight, 0x80000000);

        if (itemEntries.isEmpty()) {
            Component empty = searching
                    ? Component.translatable("itemblocker.text.no_items_match")
                    : Component.translatable(this.getEmptyListText());
            graphics.centeredText(this.font, empty, width / 2, listY + listHeight / 2, 0xFF888888);
            return;
        }

        int yOffset = listY + 5;
        ItemEntry draggedEntry = null;

        for (int i = scrollOffset; i < itemEntries.size() && i < scrollOffset + itemsPerPage; i++) {
            ItemEntry entry = itemEntries.get(i);
            int itemX = x0 + 10;

            if (entry.itemId().equals(draggedItemId)) {
                draggedEntry = entry;
                yOffset += 22;
                continue;
            }

            if (mouseX >= itemX && mouseX <= itemX + 14 && mouseY >= yOffset && mouseY <= yOffset + 14) {
                graphics.requestCursor(CursorTypes.POINTING_HAND);
            }

            this.renderItemIcon(graphics, entry, itemX, yOffset, 0f);
            this.renderItemRow(graphics, entry, yOffset, mouseX, mouseY);
            yOffset += 22;
        }

        if (draggedEntry != null) {
            if (!springingBack) {
                dragCurrentX = mouseX - dragGrabOffsetX;
                dragCurrentY = mouseY - dragGrabOffsetY;
                this.updateDragTilt(mouseX, now, deltaSeconds);
                graphics.requestCursor(DRAG_CURSOR);
            } else {
                this.stepSpring(deltaSeconds);
                dragTiltAngle = approach(dragTiltAngle, 0f, TILT_RESPONSIVENESS * 1.5f, deltaSeconds);
            }
            this.renderItemIcon(graphics, draggedEntry, dragCurrentX, dragCurrentY, dragTiltAngle);
            int normalRowY = listY + 5 + (itemEntries.indexOf(draggedEntry) - scrollOffset) * 22;
            this.renderItemRow(graphics, draggedEntry, normalRowY, mouseX, mouseY);
        }
    }


    private void updateDragTilt(int mouseX, long now, float deltaSeconds) {
        if (lastDragNanoTime == 0L) {
            lastDragMouseX = mouseX;
            lastDragNanoTime = now;
            return;
        }

        float dt = (now - lastDragNanoTime) / 1000000000f;
        lastDragNanoTime = now;

        if (dt > 0f) {
            float velX = (mouseX - lastDragMouseX) / dt;
            float targetTilt = Mth.clamp(-velX * TILT_VELOCITY_SCALE, -TILT_MAX_DEGREES, TILT_MAX_DEGREES);
            dragTiltAngle = approach(dragTiltAngle, targetTilt, TILT_RESPONSIVENESS, deltaSeconds);
        }

        lastDragMouseX = mouseX;
    }

    public static float approach(float current, float target, float speed, float deltaSeconds) {
        if (deltaSeconds <= 0f) return current;
        float t = 1f - (float) Math.exp(-speed * deltaSeconds);
        return current + (target - current) * t;
    }



    private void stepSpring(float deltaSeconds) {
        if (deltaSeconds <= 0f) {
            return;
        }

        float dx = dragOriginX - dragCurrentX;
        float dy = dragOriginY - dragCurrentY;

        float accelX = dx * SPRING_STIFFNESS - dragVelX * SPRING_DAMPING;
        float accelY = dy * SPRING_STIFFNESS - dragVelY * SPRING_DAMPING;

        dragVelX += accelX * deltaSeconds;
        dragVelY += accelY * deltaSeconds;

        dragCurrentX += dragVelX * deltaSeconds;
        dragCurrentY += dragVelY * deltaSeconds;

        boolean closeEnough = Mth.abs(dx) < SPRING_SNAP_THRESHOLD && Mth.abs(dy) < SPRING_SNAP_THRESHOLD;
        boolean slowEnough = Mth.abs(dragVelX) < SPRING_VEL_THRESHOLD && Mth.abs(dragVelY) < SPRING_VEL_THRESHOLD;

        if (closeEnough && slowEnough) {
            dragCurrentX = dragOriginX;
            dragCurrentY = dragOriginY;
            dragVelX = 0f;
            dragVelY = 0f;
            draggedItemId = null;
            springingBack = false;
            dragTiltAngle = 0f;
        }
    }

    private void renderItemIcon(GuiGraphicsExtractor graphics, @NotNull ItemEntry entry, float itemX, float itemY, float rotation) {
        ItemStack stack = entry.getItemStack();
        float jiggleTime = shakeTimers.getOrDefault(entry.itemId(), 0f);


        if (jiggleTime > 0f) {
            float progress = jiggleTime / 0.4f;
            float wave = (float) Math.sin(jiggleTime * 40f);
            rotation += wave * progress * 15f;
        }

        float itemCenterX = itemX + 8f;
        float itemCenterY = itemY + 8f;

        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(itemCenterX, itemCenterY);
        pose.rotate((float) Math.toRadians(rotation));
        pose.translate(-8f, -8f);

        if (stack != null && !stack.isEmpty()) {
            graphics.item(stack, 0, 0);
        } else {
            graphics.blit(RenderPipelines.GUI_TEXTURED, MISSING_TEXTURE, 0, 0, 0, 0, 16, 16, 16, 16);
        }
        pose.popMatrix();
    }

    private void renderItemRow(GuiGraphicsExtractor graphics, @NotNull ItemEntry entry, int yOffset, int mouseX, int mouseY) {
        ItemStack stack = entry.getItemStack();
        String displayText;

        if (stack != null && !stack.isEmpty()) {
            displayText = ItemUtil.getItemDetails(entry.getItemStack(), BlockedItemsConfig.getItemIdMode());
        } else {
            if (ItemBlockerClient.isUsingIDMode()) {
                displayText = entry.itemId();
            } else {
                displayText = ItemUtil.getItemNameFromID(entry.itemId(), true, RegistryUtils.isRegistryLoaded);
            }
        }



        if (ItemUtil.isMusicDisc(stack)) {
            displayText = ItemUtil.getMusicDiscName(stack);
        }

        int textWidth = this.font.width(displayText);
        if (textWidth > 136) {
            displayText = this.font.plainSubstrByWidth(displayText, 136).strip() + "...";
        }
        graphics.text(this.font, displayText, this.getListX() + 30, yOffset + 4, Colors.WHITE, false);

        int removeX = this.getListX() + 175;
        boolean hovered = mouseX >= removeX && mouseX <= removeX + 20 &&
                mouseY >= yOffset && mouseY <= yOffset + 16;

        if (searching) {
            if (this.isItemSelected(entry.itemId())) {
                graphics.text(this.font, "X", removeX, yOffset + 4, hovered ? 0xFFFF5555 : 0xFFAAAAAA, false);
            }
            else if (hovered) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, GREEN_TICK_TEXTURE, removeX - 6, yOffset, 0, 0, 16, 16, 16, 16);
            }
            else {
                graphics.blit(RenderPipelines.GUI_TEXTURED, TICK_TEXTURE, removeX - 6, yOffset, 0, 0, 16, 16, 16, 16);
            }
        }
        else {
            graphics.text(this.font, "X", removeX, yOffset + 4, hovered ? 0xFFFF5555 : 0xFFAAAAAA, false);
        }
    }


    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick) {

        int yOffset = this.getListY() + 5;
        List<ItemEntry> itemEntries = this.getActiveList();
        int scrollOffset = this.scrollbar.getScrollOffset();

        if (itemEntries != null) {
            for (int i = scrollOffset; i < itemEntries.size() && i < scrollOffset + itemsPerPage; i++) {
                ItemEntry entry = itemEntries.get(i);

                int itemX = this.getListX() + 10;
                int itemY = yOffset;

                if (event.x() >= itemX && event.x() <= itemX + 14 &&
                        event.y() >= itemY && event.y() <= itemY + 14) {
                    if (event.input() == InputConstants.MOUSE_BUTTON_LEFT) {
                        this.startShake(entry, 0.25f);
                    }
                    else {
                        this.startShake(entry, 0.4f);
                    }
                    if (ItemBlockerClient.isDev) {
                        Loggers.CLIENT_LOGGER.info("input = {}", event.input());
                    }
                    if (event.input() == InputConstants.MOUSE_BUTTON_LEFT) {
                        draggedItemId = entry.itemId();
                        dragOriginX = itemX;
                        dragOriginY = itemY;
                        dragGrabOffsetX = (int) (event.x() - itemX);
                        dragGrabOffsetY = (int) (event.y() - itemY);
                        dragCurrentX = itemX;
                        dragCurrentY = itemY;
                        springingBack = false;
                        dragVelX = 0f;
                        dragVelY = 0f;
                        dragTiltAngle = 0f;
                        lastDragMouseX = (float) event.x();
                        lastDragNanoTime = 0L;
                    }
                }

                yOffset += 22;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    protected List<ItemEntry> getActiveList() {
        if (searching) {
            return filteredItems;
        }
        List<ItemEntry> list = this.storedItems;
        return list == null ? List.of() : list;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (isDragging || springingBack) {
            return false;
        }
        int listY = this.getListY();
        int listHeight = this.getListHeight();

        if (mouseY >= listY && mouseY <= listY + listHeight) {
            this.scrollbar.scrollBy(-(int) verticalAmount);
        }

        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent input) {
        if (isDragging || springingBack) {
            return false;
        }
        if (input.key() == InputConstants.KEY_RCONTROL) {
            keyCount += 1;
            if (keyCount == 10) {
                this.shakeAllItems(0.8f);
                keyCount = 0;
            }
        }
        if (input.isConfirmation()) {
            this.checkItemId();
            inputField.setValue("");
        }
        List<ItemEntry> active = this.getActiveList();
        if (active.size() <= itemsPerPage) {
            return super.keyPressed(input);
        }
        if (!active.isEmpty()) {
            if (input.isDown() && !input.hasShiftDown()) {
                this.scrollbar.scrollBy(1);
                return false;
            }
            if (input.isUp() && !input.hasShiftDown()) {
                this.scrollbar.scrollBy(-1);
                return false;
            }
        }
        return super.keyPressed(input);
    }

    /**
     * For any inheritors of this screen, this method must be overridden to implement adding items and checking their item ID
     * <br><br>
     * Without overriding this method, search functionality (including adding items through search)
     * will still work if implemented, however manually inputting items will fail.
     */
    @ApiStatus.OverrideOnly
    protected void checkItemId() {
    };


    @Override
    public void onClose() {
        filteredItems.clear();
        keyCount = 0;
        editBoxQuery = "";
        searching = false;
        clearScreenEffects();
        super.onClose();
    }

    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double mouseX, double mouseY) {
        if (draggedItemId != null && !springingBack) {
            isDragging = true;
            dragCurrentX = (float) (mouseX - dragGrabOffsetX);
            dragCurrentY = (float) (mouseY - dragGrabOffsetY);
            return true;
        }
        return super.mouseDragged(event, mouseX, mouseY);
    }

    @Override
    public boolean mouseReleased(@NonNull MouseButtonEvent event) {
        isDragging = false;
        if (draggedItemId != null) {
            springingBack = true;
            lastDragNanoTime = 0L;
        }
        return super.mouseReleased(event);
    }

    /**
     * Used to make an item shake with a certain intensity
     * @param itemEntry An item entry record: Contains the item's id.
     * @param intensity Float value: The amount the item should shake between 0 - 1. Intensity is also based on tick speed, higher tick speed = higher intensity.
     */
    public void startShake(ItemEntry itemEntry, float intensity) {
        String itemId = itemEntry.itemId();
        intensity = Mth.clamp(intensity, 0, 1);
        shakeTimers.put(itemId, intensity);
    }

    /**
     * Used to make all items shake.
     * @param intensity Float value: The amount the item should shake between 0 - 1. Intensity is also based on tick speed, higher tick speed = higher intensity.
     */

    private void shakeAllItems(float intensity) {
        List<ItemEntry> itemEntries = this.getActiveList();
        int scrollOffset = this.scrollbar.getScrollOffset();
        for (int i = scrollOffset; i < itemEntries.size() && i < scrollOffset + itemsPerPage; i++) {
            ItemEntry entry = itemEntries.get(i);
            this.startShake(entry, intensity);
        }
    }

    /**
     * Clears all screen effects like dragged or shaking items from the screen.
     */

    public static void clearScreenEffects() {
        draggedItemId = null;
        springingBack = false;
        isDragging = false;
        searching = false;
        keyCount = 0;
        shakeTimers.clear();
    }

    protected int getScrollOffset() {
        return this.scrollbar.getScrollOffset();
    }

    protected void resetScrollOffset() {
        this.scrollbar.reset();
    }

    protected void incrementScrollOffset() {
        this.scrollbar.scrollBy(1);
    }

    protected void decrementScrollOffset() {
        this.scrollbar.scrollBy(-1);
    }

    @Override
    public void tick() {
        shakeTimers.replaceAll((_, time) -> Math.max(0f, time - 0.05f));
        shakeTimers.values().removeIf(t -> t <= 0f);
    }

    public static void sortList(List<ItemEntry> list) {
        list.sort(Comparator.comparing(
                entry -> {
                    ItemStack stack = entry.getItemStack();
                    if (ItemUtil.isMusicDisc(stack)) {
                        return ItemUtil.getMusicDiscName(stack);
                    }
                    if (stack != null && !stack.isEmpty()) {
                        return stack.getHoverName().getString();
                    }
                    return entry.itemId();
                },
                String.CASE_INSENSITIVE_ORDER
        ));
    }

    public void refreshResults() {
        if (!searching) {
            return;
        }
        filteredItems.clear();

        String query = editBoxQuery.trim().toLowerCase(Locale.ROOT);
        if (query.startsWith("#")) {
            Set<String> tagged = this.collectItemsInMatchingTags(query.substring(1).trim().replace(' ', '_'));
            for (ItemEntry entry : allItems) {
                if (tagged.contains(entry.itemId())) {
                    filteredItems.add(entry);
                }
            }
        }
        else if (query.isEmpty()) {
            filteredItems.addAll(allItems);
        } else {
            String idQuery = query.replace(' ', '_');
            for (ItemEntry entry : allItems) {
                if (matchesQuery(entry, query, idQuery)) {
                    filteredItems.add(entry);
                }
            }
        }
        if (this.scrollbar != null) {
            this.scrollbar.reset();
        }
    }

    private Set<String> collectItemsInMatchingTags(String searchTerm) {
        int colonIndex = searchTerm.indexOf(':');
        Predicate<Identifier> matcher;
        if (colonIndex == -1) {
            matcher = id -> id.getPath().contains(searchTerm);
        } else {
            String nsMatcher = searchTerm.substring(0, colonIndex).trim();
            String pathMatcher = searchTerm.substring(colonIndex + 1).trim();
            matcher = id -> id.getNamespace().contains(nsMatcher) && id.getPath().contains(pathMatcher);
        }

        Set<String> result = new HashSet<>();
        BuiltInRegistries.ITEM.getTags()
                .filter(named -> matcher.test(named.key().location()))
                .forEach(named -> named.forEach(holder ->
                        result.add(BuiltInRegistries.ITEM.getKey(holder.value()).toString())));
        return result;
    }

    private boolean matchesQuery(ItemEntry entry, String query, String idQuery) {
        if (entry.itemId().toLowerCase(Locale.ROOT).contains(idQuery)) {
            return true;
        }
        ItemStack stack = entry.getItemStack();
        if (ItemUtil.isMusicDisc(stack)) {
            return stack != null && !stack.isEmpty()
                    &&  ItemUtil.getMusicDiscName(stack).toLowerCase(Locale.ROOT).contains(query);
        }
        return stack != null && !stack.isEmpty()
                && stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query);
    }

    /**
     * This is used to add all items loaded into the registry to the item list.
     * <br><br>
     * Before this, items were added every {@link init()} call which wasn't too good for performance.
     * This method can be only be called once to prevent the list from having duplicates and adding too many items unnecessarily
     */
    public static void populateItems() {
        if (isDirty()) {
            return;
        }
        Set<Identifier> registryList = BuiltInRegistries.ITEM.keySet();
        for (final Identifier id : registryList) {
            Item item = BuiltInRegistries.ITEM.getValue(id);
            String itemId = ItemUtil.getItemDetails(item.getDefaultInstance(), ItemIDMode.USE_ITEM_ID);
            allItems.add(new ItemEntry(itemId));
        }
        if (BlockedItemsConfig.listItemsAlphabetically()) {
            sortList(allItems);
        }
        markDirty();
    }

    private static boolean isDirty() {
        return isDirty;
    }

    private static void markDirty() {
        isDirty = true;
    }

    public static class WidgetGraphics {


        public void line(
                GuiGraphicsExtractor graphics,
                float x1,
                float y1,
                float x2,
                float y2,
                float thickness,
                int color
        ) {
            float dx = x2 - x1;
            float dy = y2 - y1;
            float length = Mth.sqrt(dx * dx + dy * dy);
            float angle = (float) Mth.atan2(dy, dx);

            Matrix3x2fStack pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(x1, y1);
            pose.rotate(angle);
            pose.translate(0, -thickness / 2f);

            graphics.fill(0, 0, Math.round(length), Math.max(1, Math.round(thickness)), color);

            pose.popMatrix();
        }

        public void arrow(
                GuiGraphicsExtractor graphics,
                int x1,
                int y1,
                int x2,
                int y2,
                float thickness,
                float headLength,
                int color
        ) {
            line(graphics, x1, y1, x2, y2, thickness, color);

            float angle = (float) Math.atan2(y2 - y1, x2 - x1);
            float spread = (float) Math.toRadians(25);

            float leftX = x2 - headLength * Mth.cos(angle - spread);
            float leftY = y2 - headLength * Mth.sin(angle - spread);
            float rightX = x2 - headLength * Mth.cos(angle + spread);
            float rightY = y2 - headLength * Mth.sin(angle + spread);

            line(graphics, x2, y2, leftX, leftY, thickness, color);
            line(graphics, x2, y2, rightX, rightY, thickness, color);
        }

    }

}