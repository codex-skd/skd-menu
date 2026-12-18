package com.skd.menu;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Reusable theme renderer. Draws everything from the palette when a theme has no sprite
 * textures, and switches to 9-sliced sprite drawing as soon as textures are provided.
 */
public final class ThemeRenderer {
    private ThemeRenderer() {}

    public static void renderBackground(GuiGraphicsExtractor graphics, int screenWidth, int screenHeight, ThemeConfig theme) {
        renderBackground(graphics, screenWidth, screenHeight, theme, 1f);
    }

    /** Same as above, but drawn with the given opacity (0..1) so whatever is behind the screen shows through. */
    public static void renderBackground(GuiGraphicsExtractor graphics, int screenWidth, int screenHeight, ThemeConfig theme, float alpha) {
        try {
            UserConfig user = UserConfig.getInstance();
            String url = user.effectiveBackgroundUrl();
            if (!url.isEmpty()) {
                Identifier texture = TextureResolver.resolve(url);
                if (texture != null) {
                    renderCover(graphics, url, texture, screenWidth, screenHeight, userZoomScale(theme, user), alpha);
                    renderOverlay(graphics, screenWidth, screenHeight, theme, alpha);
                    return;
                }
                // Still downloading (or failed): keep showing the theme background underneath.
            }
            renderThemeBackground(graphics, screenWidth, screenHeight, theme, alpha);
        } catch (Exception e) {
            ThemeManager.logRenderError("ThemeRenderer.background", e);
            try {
                graphics.fill(0, 0, screenWidth, screenHeight, scaleAlpha(theme.palette.panelDeep(), alpha));
            } catch (Exception ignored) {}
        }
    }

    private static void renderThemeBackground(GuiGraphicsExtractor graphics, int screenWidth, int screenHeight, ThemeConfig theme, float alpha) {
        ThemeConfig.Background bg = theme.background;
        if (bg == null || "color".equals(bg.type)) {
            graphics.fill(0, 0, screenWidth, screenHeight, scaleAlpha(theme.palette.panelDeep(), alpha));
            renderOverlay(graphics, screenWidth, screenHeight, theme, alpha);
            return;
        }

        Identifier texture = TextureResolver.resolve(bg.image);
        if (texture == null) {
            graphics.fill(0, 0, screenWidth, screenHeight, scaleAlpha(theme.palette.panelDeep(), alpha));
            renderOverlay(graphics, screenWidth, screenHeight, theme, alpha);
            return;
        }

        if ("stretch".equals(bg.fit)) {
            blitUv(graphics, bg.image, texture, screenWidth, screenHeight, 0f, 1f, 0f, 1f, alpha);
        } else {
            boolean zoom = UserConfig.getInstance().backgroundZoom;
            float scale = zoom ? computeZoomScale(bg.effect) : 1f;
            renderCover(graphics, bg.image, texture, screenWidth, screenHeight, scale, alpha);
        }
        renderOverlay(graphics, screenWidth, screenHeight, theme, alpha);
    }

    /** Draws a texture with "cover" fit (preserves aspect ratio, crops the overflow) and optional zoom. */
    private static void renderCover(GuiGraphicsExtractor graphics, String ref, Identifier texture,
                                    int screenWidth, int screenHeight, float scale, float alpha) {
        float u0 = 0f, u1 = 1f, v0 = 0f, v1 = 1f;
        int[] dims = TextureResolver.dimensions(ref);
        if (dims != null && dims[0] > 0 && dims[1] > 0) {
            float imageAspect = dims[0] / (float) dims[1];
            float screenAspect = screenWidth / (float) Math.max(1, screenHeight);

            float visibleW, visibleH;
            if (imageAspect > screenAspect) {
                visibleW = screenAspect / imageAspect;
                visibleH = 1f;
            } else {
                visibleW = 1f;
                visibleH = imageAspect / screenAspect;
            }

            visibleW = Math.max(0.0001f, Math.min(1f, visibleW / Math.max(0.0001f, scale)));
            visibleH = Math.max(0.0001f, Math.min(1f, visibleH / Math.max(0.0001f, scale)));

            u0 = (1f - visibleW) / 2f;
            u1 = 1f - u0;
            v0 = (1f - visibleH) / 2f;
            v1 = 1f - v0;
        }

        blitUv(graphics, ref, texture, screenWidth, screenHeight, u0, u1, v0, v1, alpha);
    }

    /** Full-screen blit of a UV window; below full opacity it uses the tinted pixel-based overload. */
    private static void blitUv(GuiGraphicsExtractor graphics, String ref, Identifier texture, int screenWidth, int screenHeight,
                               float u0, float u1, float v0, float v1, float alpha) {
        int[] dims = alpha < 1f ? TextureResolver.dimensions(ref) : null;
        if (dims == null || dims[0] <= 0 || dims[1] <= 0) {
            graphics.blit(texture, 0, 0, screenWidth, screenHeight, u0, u1, v0, v1);
            return;
        }
        int srcW = Math.max(1, Math.round((u1 - u0) * dims[0]));
        int srcH = Math.max(1, Math.round((v1 - v0) * dims[1]));
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, u0 * dims[0], v0 * dims[1],
            screenWidth, screenHeight, srcW, srcH, dims[0], dims[1], ARGB.white(Math.max(0f, alpha)));
    }

    /** Multiplies the alpha channel of an ARGB color by {@code alpha} (0..1). */
    private static int scaleAlpha(int color, float alpha) {
        if (alpha >= 1f) return color;
        int a = Math.round(((color >>> 24) & 0xFF) * Math.max(0f, alpha));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static float userZoomScale(ThemeConfig theme, UserConfig user) {
        if (!user.backgroundZoom) return 1f;
        ThemeConfig.Effect effect = theme.background != null ? theme.background.effect : null;
        if (effect != null && "zoom".equals(effect.type) && effect.durationMs > 0) {
            return computeZoomScale(effect);
        }
        return computeZoomScale("zoom", 20000, 1.0f, 1.15f);
    }

    private static void renderOverlay(GuiGraphicsExtractor graphics, int width, int height, ThemeConfig theme, float alpha) {
        String overlay = theme.background != null ? theme.background.overlay : null;
        if (overlay == null || overlay.isBlank()) return;
        int color = ThemeConfig.color(overlay, 0);
        if (color != 0) graphics.fill(0, 0, width, height, scaleAlpha(color, alpha));
    }

    /** Smooth breathing zoom oscillating between minScale and maxScale over durationMs. */
    private static float computeZoomScale(ThemeConfig.Effect effect) {
        if (effect == null) return 1f;
        return computeZoomScale(effect.type, effect.durationMs, effect.minScale, effect.maxScale);
    }

    private static float computeZoomScale(String type, int durationMs, float minScale, float maxScale) {
        if (!"zoom".equals(type) || durationMs <= 0) return 1f;
        double t = (System.currentTimeMillis() % durationMs) / (double) durationMs;
        double wave = 0.5 - 0.5 * Math.cos(t * Math.PI * 2);
        return (float) (minScale + (maxScale - minScale) * wave);
    }

    public static void renderLogos(GuiGraphicsExtractor graphics, Screen screen, MenuConfig.LogosConfig logos) {
        if (logos == null) return;
        renderLogo(graphics, screen, logos.topLeft, true);
        renderLogo(graphics, screen, logos.topRight, false);
    }

    private static void renderLogo(GuiGraphicsExtractor graphics, Screen screen, MenuConfig.LogoConfig logo, boolean anchorLeft) {
        if (logo == null || !logo.enabled || logo.image == null || logo.image.isEmpty()) return;
        Identifier texture = TextureResolver.resolve(logo.image);
        if (texture == null) return;

        int height = logo.height > 0 ? logo.height : 48;
        int width = logo.width;
        if (width <= 0) {
            int[] dims = TextureResolver.dimensions(logo.image);
            width = (dims != null && dims[1] > 0) ? Math.round(height * (dims[0] / (float) dims[1])) : height;
        }
        int y = (logo.y == -1) ? 10 : Math.round(logo.y / 100f * screen.height);
        int x;
        if (logo.x == -1) x = anchorLeft ? 10 : screen.width - width - 10;
        else x = Math.round(logo.x / 100f * screen.width);

        graphics.blit(texture, x, y, x + width, y + height, 0.0F, 1.0F, 0.0F, 1.0F);
    }

    public static void drawButton(GuiGraphicsExtractor graphics, ThemeConfig theme, int x, int y, int width, int height,
                                  boolean hovered, boolean active) {
        ThemeConfig.Buttons buttons = theme.buttons;
        ThemeConfig.Sprites sprites = buttons.sprites;
        boolean pressed = active && hovered && Minecraft.getInstance().mouseHandler.isLeftPressed();

        String ref = !active
            ? first(sprites.disabled, sprites.normal)
            : pressed
                ? first(sprites.pressed, sprites.hover, sprites.normal)
                : hovered
                    ? first(sprites.hover, sprites.normal)
                    : sprites.normal;

        Identifier texture = TextureResolver.resolve(ref);
        if (texture != null) {
            drawNineSlice(graphics, texture, ref, x, y, width, height, buttons.nineSlice);
            if (hovered && active && buttons.hoverGlow) {
                graphics.outline(x, y, width, height, withAlpha(theme.palette.glow(), 0xCC));
            }
            return;
        }

        ThemeConfig.Palette palette = theme.palette;
        int fill = !active
            ? palette.buttonDisabled()
            : pressed
                ? palette.buttonPressed()
                : hovered
                    ? palette.buttonHover()
                    : palette.buttonNormal();
        int bright = pressed ? palette.accentDeep() : palette.accentBright();
        int deep = pressed ? palette.accentBright() : palette.accentDeep();

        graphics.fill(x, y, x + width, y + height, palette.accentDeep());
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, fill);

        // 1px brass bevel: bright top/left, deep bottom/right (inverted while pressed).
        graphics.fill(x + 1, y + 1, x + width - 1, y + 2, bright);
        graphics.fill(x + 1, y + 1, x + 2, y + height - 1, bright);
        graphics.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, deep);
        graphics.fill(x + width - 2, y + 1, x + width - 1, y + height - 1, deep);

        if (buttons.hoverGlow) {
            int glow = hovered && active
                ? withAlpha(palette.glow(), 0xD0)
                : withAlpha(palette.glowDark(), 0x90);
            graphics.outline(x + 2, y + 2, width - 4, height - 4, glow);
        }
    }

    /**
     * Slider: themed track, filled portion and handle, then the vanilla-provided label centered
     * using the palette text color. The caller cancels the vanilla sprite pass.
     */
    public static void drawSlider(GuiGraphicsExtractor graphics, ThemeConfig theme, int x, int y, int width, int height,
                                  double value, boolean hovered, boolean active, Component message) {
        ThemeConfig.Palette palette = theme.palette;
        int background = active ? palette.panel() : palette.buttonDisabled();
        int border = active ? palette.panelBorder() : palette.accentDeep();
        graphics.fill(x, y, x + width, y + height, border);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, background);

        int trackX = x + 3;
        int trackY = y + height / 2 - 1;
        int trackWidth = Math.max(1, width - 6);
        graphics.fill(trackX, trackY, trackX + trackWidth, trackY + 2, palette.panelDeep());

        int filled = (int) Math.round(Math.max(0.0, Math.min(1.0, value)) * trackWidth);
        if (filled > 0) {
            graphics.fill(trackX, trackY, trackX + filled, trackY + 2, active ? palette.glowDeep() : palette.accentDeep());
        }

        int handleWidth = 8;
        int handleX = x + (int) Math.round(Math.max(0.0, Math.min(1.0, value)) * Math.max(0, width - handleWidth));
        graphics.fill(handleX, y + 2, handleX + handleWidth, y + height - 2, palette.accentDeep());
        graphics.fill(handleX + 1, y + 3, handleX + handleWidth - 1, y + height - 3,
            active && hovered ? palette.accentBright() : palette.accent());

        if (message != null) {
            graphics.centeredText(Minecraft.getInstance().font, message, x + width / 2, y + (height - 8) / 2,
                active ? buttonTextColor(theme, true) : palette.textMuted());
        }
    }

    public static void drawPanel(GuiGraphicsExtractor graphics, ThemeConfig theme, int x, int y, int width, int height) {
        ThemeConfig.Panels panel = theme.panels;
        Identifier texture = TextureResolver.resolve(panel.sprite);
        if (texture != null) {
            drawNineSlice(graphics, texture, panel.sprite, x, y, width, height, panel.nineSlice);
            return;
        }
        int fill = ThemeConfig.color(panel.fillColor, theme.palette.panel());
        int border = ThemeConfig.color(panel.borderColor, theme.palette.panelBorder());
        graphics.fill(x, y, x + width, y + height, border);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, fill);
    }

    public static int buttonTextColor(ThemeConfig theme, boolean active) {
        if (!active) return theme.palette.textMuted();
        int override = ThemeConfig.color(theme.buttons.textColor, 0);
        return override != 0 ? override : theme.palette.text();
    }

    private static void drawNineSlice(GuiGraphicsExtractor graphics, Identifier texture, String ref,
                                      int x, int y, int width, int height, ThemeConfig.NineSlice slice) {
        int[] dims = TextureResolver.dimensions(ref);
        if (dims == null || dims[0] <= 0 || dims[1] <= 0) {
            graphics.blit(texture, x, y, x + width, y + height, 0.0F, 1.0F, 0.0F, 1.0F);
            return;
        }

        int textureWidth = dims[0];
        int textureHeight = dims[1];
        int left = Math.max(0, Math.min(slice.left, textureWidth / 2));
        int right = Math.max(0, Math.min(slice.right, textureWidth / 2));
        int top = Math.max(0, Math.min(slice.top, textureHeight / 2));
        int bottom = Math.max(0, Math.min(slice.bottom, textureHeight / 2));

        if (width < left + right || height < top + bottom) {
            graphics.blit(texture, x, y, x + width, y + height, 0.0F, 1.0F, 0.0F, 1.0F);
            return;
        }

        int innerWidth = textureWidth - left - right;
        int innerHeight = textureHeight - top - bottom;
        int destInnerWidth = width - left - right;
        int destInnerHeight = height - top - bottom;

        // Corners.
        blitPart(graphics, texture, x, y, 0, 0, left, top, left, top, textureWidth, textureHeight);
        blitPart(graphics, texture, x + width - right, y, textureWidth - right, 0, right, top, right, top, textureWidth, textureHeight);
        blitPart(graphics, texture, x, y + height - bottom, 0, textureHeight - bottom, left, bottom, left, bottom, textureWidth, textureHeight);
        blitPart(graphics, texture, x + width - right, y + height - bottom, textureWidth - right, textureHeight - bottom,
            right, bottom, right, bottom, textureWidth, textureHeight);

        // Edges.
        blitPart(graphics, texture, x + left, y, left, 0, destInnerWidth, top, innerWidth, top, textureWidth, textureHeight);
        blitPart(graphics, texture, x + left, y + height - bottom, left, textureHeight - bottom,
            destInnerWidth, bottom, innerWidth, bottom, textureWidth, textureHeight);
        blitPart(graphics, texture, x, y + top, 0, top, left, destInnerHeight, left, innerHeight, textureWidth, textureHeight);
        blitPart(graphics, texture, x + width - right, y + top, textureWidth - right, top,
            right, destInnerHeight, right, innerHeight, textureWidth, textureHeight);

        // Center.
        blitPart(graphics, texture, x + left, y + top, left, top,
            destInnerWidth, destInnerHeight, innerWidth, innerHeight, textureWidth, textureHeight);
    }

    private static void blitPart(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier texture,
                                 int dx, int dy, float u, float v, int dw, int dh, int sw, int sh,
                                 int textureWidth, int textureHeight) {
        if (dw <= 0 || dh <= 0 || sw <= 0 || sh <= 0) return;
        graphics.blit(pipeline, texture, dx, dy, u, v, dw, dh, sw, sh, textureWidth, textureHeight);
    }

    private static void blitPart(GuiGraphicsExtractor graphics, Identifier texture, int dx, int dy, float u, float v,
                                 int dw, int dh, int sw, int sh, int textureWidth, int textureHeight) {
        blitPart(graphics, RenderPipelines.GUI_TEXTURED, texture, dx, dy, u, v, dw, dh, sw, sh, textureWidth, textureHeight);
    }

    private static String first(String... values) {
        if (values == null) return null;
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return null;
    }

    private static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }
}
