package com.skd.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Edit mode for the title-screen button layout: one draggable rectangle per button built on the
 * title screen (same positions the title computed, including user.json overrides). Dragging with
 * the left button moves a button; Save writes the new positions as screen percentages into
 * {@code user.json}; Reset clears all overrides; Cancel discards.
 */
public class ButtonEditScreen extends Screen {
    private static final int MIN_BUTTON_WIDTH = 20;
    private static final int GAP = 8;

    private final Screen parent;
    private ThemeConfig theme;
    private final List<DraggableButton> draggables = new ArrayList<>();
    private int barY;
    private int hintY;
    private int barX;
    private int barWidth;

    public ButtonEditScreen(Screen parent) {
        super(Component.translatable("skd_menu.buttons.edit_title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        theme = ThemeManager.activeThemeForScreen(this);
        draggables.clear();
        for (ButtonLayout.Built built : ButtonLayout.builtButtons()) {
            DraggableButton d = new DraggableButton(built);
            draggables.add(d);
            addRenderableWidget(d);
        }

        int rowHeight = Math.max(18, Math.min(20, height / 12));
        barWidth = Math.min(380, Math.max(40, width - 16));
        barX = Math.max(0, (width - barWidth) / 2);
        barY = Math.max(0, height - rowHeight - 8);
        hintY = Math.max(0, barY - rowHeight - 8);

        int buttonWidth = Math.max(MIN_BUTTON_WIDTH, (barWidth - 2 * GAP) / 3);
        int thirdWidth = Math.max(MIN_BUTTON_WIDTH, barWidth - 2 * (buttonWidth + GAP));
        addRenderableWidget(Button.builder(Component.translatable("skd_menu.buttons.save"), button -> save())
            .bounds(barX, barY, buttonWidth, rowHeight).build());
        addRenderableWidget(Button.builder(Component.translatable("skd_menu.settings.reset"), button -> reset())
            .bounds(barX + buttonWidth + GAP, barY, buttonWidth, rowHeight).build());
        addRenderableWidget(Button.builder(Component.translatable("skd_menu.settings.cancel"), button -> backToSettings())
            .bounds(barX + 2 * (buttonWidth + GAP), barY, thirdWidth, rowHeight).build());
    }

    /** Writes the dragged positions into user.json as screen percentages and returns to settings. */
    private void save() {
        UserConfig user = UserConfig.getInstance();
        for (DraggableButton d : draggables) {
            if (!d.moved) continue;
            user.setButtonPosition(d.id,
                ButtonLayout.pixelsToPercent(d.getX(), width),
                ButtonLayout.pixelsToPercent(d.getY(), height));
        }
        UserConfig.save();
        if (parent instanceof SkdSettingsScreen settings) settings.commitButtons();
        backToSettings();
    }

    /** Clears every button override and restores the computed default positions on screen. */
    private void reset() {
        UserConfig.getInstance().clearButtonOverrides();
        for (DraggableButton d : draggables) {
            d.setX(ButtonLayout.clampOnScreen(d.defaultX, d.getWidth(), width));
            d.setY(ButtonLayout.clampOnScreen(d.defaultY, d.getHeight(), height));
            d.moved = false;
        }
    }

    private void backToSettings() {
        Minecraft.getInstance().setScreenAndShow(parent != null ? parent : new TitleScreen());
    }

    @Override
    public void onClose() {
        backToSettings();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (theme == null) {
            super.extractBackground(graphics, mouseX, mouseY, partialTick);
            return;
        }
        try {
            ThemeRenderer.renderBackground(graphics, width, height, theme);
            int midY = height / 2;
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(width / 2f, midY - 14f);
            pose.scale(2.5f, 2.5f);
            graphics.centeredText(font, title, 0, 0, theme.palette.accentBright());
            pose.popMatrix();
            graphics.centeredText(font, Component.translatable("skd_menu.buttons.edit_hint"),
                width / 2, midY + 12, theme.palette.textDim());
        } catch (Exception e) {
            ThemeManager.logRenderError("ButtonEditScreen", e);
        }
    }

    /** A themed rectangle representing one title-screen button; draggable with the left mouse button. */
    private class DraggableButton extends AbstractWidget {
        public final String id;
        public final int defaultX;
        public final int defaultY;
        public boolean moved;
        private final boolean foreign;
        private boolean dragging;
        private double grabOffsetX;
        private double grabOffsetY;

        DraggableButton(ButtonLayout.Built built) {
            super(built.x, built.y, Math.max(MIN_BUTTON_WIDTH, built.width), Math.max(MIN_BUTTON_WIDTH, built.height),
                built.label != null ? Component.literal(built.label)
                    : Component.translatable(UserConfig.vanillaKey(built.id)));
            this.id = built.id;
            this.defaultX = built.defaultX;
            this.defaultY = built.defaultY;
            this.foreign = UserConfig.isForeignButton(built.id);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (event.button() == 0 && isMouseOver(event.x(), event.y())) {
                dragging = true;
                grabOffsetX = event.x() - getX();
                grabOffsetY = event.y() - getY();
                return true;
            }
            return false;
        }

        @Override
        public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
            if (!dragging) return false;
            int newX = ButtonLayout.clampOnScreen((int) Math.round(event.x() - grabOffsetX), getWidth(), ButtonEditScreen.this.width);
            int newY = ButtonLayout.clampOnScreen((int) Math.round(event.y() - grabOffsetY), getHeight(), ButtonEditScreen.this.height);
            if (newX != getX() || newY != getY()) {
                setX(newX);
                setY(newY);
                moved = true;
            }
            return true;
        }

        @Override
        public boolean mouseReleased(MouseButtonEvent event) {
            if (dragging) {
                dragging = false;
                return true;
            }
            return false;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            try {
                if (foreign) {
                    drawForeignPlaceholder(graphics);
                    return;
                }
                if (theme != null) {
                    ThemeRenderer.drawButton(graphics, theme, getX(), getY(), getWidth(), getHeight(), isHoveredOrFocused(), true);
                    graphics.centeredText(Minecraft.getInstance().font, getMessage(), getX() + getWidth() / 2,
                        getY() + (getHeight() - 8) / 2, ThemeRenderer.buttonTextColor(theme, true));
                    if (dragging) {
                        int glow = (0xCC << 24) | (theme.palette.glow() & 0x00FFFFFF);
                        graphics.outline(getX(), getY(), getWidth(), getHeight(), glow);
                    }
                } else {
                    graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0xFF26221A);
                    graphics.outline(getX(), getY(), getWidth(), getHeight(), dragging ? 0xCC2DD4BF : 0xFFA87B2E);
                    graphics.centeredText(Minecraft.getInstance().font, getMessage(), getX() + getWidth() / 2,
                        getY() + (getHeight() - 8) / 2, 0xFFF2EAD7);
                }
            } catch (Exception e) {
                ThemeManager.logRenderError("ButtonEditScreen.widget", e);
            }
        }

        /** Foreign widgets have no SKD styling: draw an outline with their real size plus a short label. */
        private void drawForeignPlaceholder(GuiGraphicsExtractor graphics) {
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            int border = dragging ? 0xCC2DD4BF
                : (theme != null ? (0xCC << 24) | (theme.palette.glow() & 0x00FFFFFF) : 0xFFA87B2E);
            graphics.fill(x, y, x + w, y + h, 0x66000000);
            graphics.outline(x, y, w, h, border);
            if (dragging) graphics.outline(x - 1, y - 1, w + 2, h + 2, border);

            var font = Minecraft.getInstance().font;
            int color = theme != null ? theme.palette.textDim() : 0xFFF2EAD7;
            int textWidth = font.width(getMessage());
            if (textWidth + 4 <= w) {
                graphics.centeredText(font, getMessage(), x + w / 2, y + (h - 8) / 2, color);
            } else {
                int textX = ButtonLayout.clampOnScreen(x, textWidth, ButtonEditScreen.this.width);
                int textY = y - 10 >= 0 ? y - 10 : y + h + 2;
                graphics.text(font, getMessage(), textX, textY, color);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
