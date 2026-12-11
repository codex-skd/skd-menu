package com.skd.menu.mixin;

import com.skd.menu.ThemeConfig;
import com.skd.menu.ThemeManager;
import com.skd.menu.ThemeRenderer;
import com.skd.menu.UserConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla panorama/blur/dirt background with the theme background for every screen
 * whose {@code screens.*} switch is enabled. Screens that override {@code extractBackground}
 * without calling super (e.g. inventories) are intentionally untouched.
 */
@Mixin(Screen.class)
public class ScreenMixin {
    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void skd$renderThemeBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        ThemeConfig theme = ThemeManager.activeThemeForScreen(screen);
        if (theme == null) return;

        try {
            ThemeRenderer.renderBackground(graphics, screen.width, screen.height, theme, skd$backgroundAlpha(screen, theme));
            Minecraft.getInstance().gui.hud.extractDeferredSubtitles();
            ci.cancel();
        } catch (Exception e) {
            ThemeManager.logRenderError("ScreenMixin", e);
        }
    }

    /** Opacity of the theme background: translucent only on the pause menu inside a world, opaque everywhere else. */
    private static float skd$backgroundAlpha(Screen screen, ThemeConfig theme) {
        if (Minecraft.getInstance().level == null || !"pause".equals(ThemeManager.classify(screen))) return 1f;
        float user = UserConfig.getInstance().pauseAlpha;
        float value = user >= 0f ? user : theme.background.pauseAlpha;
        return Math.max(0f, Math.min(1f, value));
    }

    /**
     * Screens that override {@code extractBackground} without calling super (e.g. the NeoForge mod list or
     * loading/progress screens) still reach the vanilla panorama through this method: draw the theme
     * background in its place. Not reached when the HEAD hook above already handled the screen.
     */
    @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
    private void skd$replacePanorama(GuiGraphicsExtractor graphics, float partialTick, CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        ThemeConfig theme = ThemeManager.activeThemeForScreen(screen);
        if (theme == null) return;

        try {
            ThemeRenderer.renderBackground(graphics, screen.width, screen.height, theme, skd$backgroundAlpha(screen, theme));
            ci.cancel();
        } catch (Exception e) {
            ThemeManager.logRenderError("ScreenMixin.panorama", e);
        }
    }

    /** The vanilla blur is drawn over the panorama; skip it on themed screens so the theme background stays sharp. */
    @Inject(method = "extractBlurredBackground", at = @At("HEAD"), cancellable = true)
    private void skd$skipBlur(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        if (Minecraft.getInstance().level != null) return;
        if (ThemeManager.activeThemeForScreen(screen) != null) ci.cancel();
    }
}
