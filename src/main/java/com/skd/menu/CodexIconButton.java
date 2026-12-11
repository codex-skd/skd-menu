package com.skd.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Small themed icon (pixel-art Codex emblem) that opens the SKD Codex website through the vanilla
 * link-confirmation dialog, with a bobbing arrow beside it that invites players to click.
 */
public class CodexIconButton extends AbstractWidget {
    public static final String WEB_URL = "https://codex.skdragons.com/";

    /** 12x12 pixel-art emblem: 0 none, 1 brass, 2 cover, 3 teal glow, 4 parchment. */
    private static final int[][] ICON = {
        {0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0},
        {1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1},
        {1, 2, 1, 1, 1, 1, 1, 1, 1, 1, 2, 1},
        {1, 2, 1, 4, 4, 4, 4, 4, 4, 1, 2, 1},
        {1, 2, 1, 4, 3, 3, 3, 3, 4, 1, 2, 1},
        {1, 2, 1, 4, 3, 3, 3, 3, 4, 1, 2, 1},
        {1, 2, 1, 4, 4, 4, 4, 4, 4, 1, 2, 1},
        {1, 2, 1, 1, 1, 1, 1, 1, 1, 1, 2, 1},
        {1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1},
        {1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1},
        {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
    };

    /** 7x5 pixel arrow pointing left; mirrored when it has to point right. */
    private static final int[][] ARROW = {
        {0, 0, 1, 0, 0, 0, 0},
        {0, 1, 1, 1, 1, 1, 1},
        {1, 1, 1, 1, 1, 1, 1},
        {0, 1, 1, 1, 1, 1, 1},
        {0, 0, 1, 0, 0, 0, 0},
    };

    /** Width of the arrow in pixels (2 px per cell), used by callers to check there is room. */
    public static final int ARROW_WIDTH = 14;

    private final ThemeConfig theme;
    private final Screen owner;
    /** True when the arrow sits to the left of the icon (pointing right), false when it sits to the right (pointing left). */
    private final boolean arrowOnLeft;

    public CodexIconButton(int x, int y, int size, ThemeConfig theme, Screen owner, boolean arrowOnLeft) {
        super(x, y, size, size, Component.translatable("skd_menu.web.open"));
        this.theme = theme;
        this.owner = owner;
        this.arrowOnLeft = arrowOnLeft;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        playButtonClickSound(Minecraft.getInstance().getSoundManager());
        try {
            ConfirmLinkScreen.confirmLinkNow(owner, WEB_URL);
        } catch (Exception e) {
            ThemeManager.logRenderError("CodexIconButton.click", e);
        }
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        try {
            boolean hover = isHoveredOrFocused();
            ThemeRenderer.drawButton(graphics, theme, getX(), getY(), getWidth(), getHeight(), hover, true);
            drawIcon(graphics, hover);
            if (hover) {
                int glow = (0xCC << 24) | (theme.palette.glow() & 0x00FFFFFF);
                graphics.outline(getX(), getY(), getWidth(), getHeight(), glow);
            }
            drawArrow(graphics);
        } catch (Exception e) {
            ThemeManager.logRenderError("CodexIconButton.render", e);
        }
    }

    private void drawIcon(GuiGraphicsExtractor graphics, boolean hover) {
        int cell = Math.max(1, (Math.min(getWidth(), getHeight()) - 4) / 12);
        int ox = getX() + (getWidth() - cell * 12) / 2;
        int oy = getY() + (getHeight() - cell * 12) / 2;
        int[] colors = {
            0,
            hover ? theme.palette.accentBright() : theme.palette.accent(),
            theme.palette.buttonHover() | 0xFF000000,
            theme.palette.glow() | 0xFF000000,
            theme.palette.text() | 0xFF000000
        };
        for (int r = 0; r < 12; r++) {
            for (int c = 0; c < 12; c++) {
                int code = ICON[r][c];
                if (code != 0) {
                    graphics.fill(ox + c * cell, oy + r * cell, ox + (c + 1) * cell, oy + (r + 1) * cell, colors[code]);
                }
            }
        }
    }

    private void drawArrow(GuiGraphicsExtractor graphics) {
        int bob = (int) Math.round(Math.sin(System.currentTimeMillis() / 220.0) * 3);
        int ax = arrowOnLeft
            ? getX() - 6 - ARROW_WIDTH - bob
            : getX() + getWidth() + 6 + bob;
        int ay = getY() + (getHeight() - 10) / 2;
        int shadow = 0xFF000000;
        int arrow = theme.palette.accentBright() | 0xFF000000;
        for (int pass = 0; pass < 2; pass++) {
            int offset = pass == 0 ? 1 : 0;
            int color = pass == 0 ? shadow : arrow;
            for (int r = 0; r < 5; r++) {
                for (int c = 0; c < 7; c++) {
                    int col = arrowOnLeft ? 6 - c : c;
                    if (ARROW[r][col] == 1) {
                        graphics.fill(ax + c * 2 + offset, ay + r * 2 + offset, ax + c * 2 + 2 + offset, ay + r * 2 + 2 + offset, color);
                    }
                }
            }
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
