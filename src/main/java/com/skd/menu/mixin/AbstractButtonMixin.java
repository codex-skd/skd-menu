package com.skd.menu.mixin;

import com.skd.menu.ThemeConfig;
import com.skd.menu.ThemeManager;
import com.skd.menu.ThemeRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Routes every plain vanilla button ({@code AbstractButton} descendants, buttons/sliders' labels
 * included) through the theme renderer while leaving any non-button widget alone.
 */
@Mixin(AbstractButton.class)
public class AbstractButtonMixin {
    @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
    private void skd$renderThemeButton(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        AbstractButton button = (AbstractButton) (Object) this;
        ThemeConfig theme = ThemeManager.activeThemeForScreen(Minecraft.getInstance().gui.screen());
        if (theme == null) return;

        try {
            ThemeRenderer.drawButton(graphics, theme, button.getX(), button.getY(), button.getWidth(), button.getHeight(),
                button.isHoveredOrFocused(), button.isActive());
            ci.cancel();
        } catch (Exception e) {
            ThemeManager.logRenderError("AbstractButtonMixin", e);
        }
    }

    @Inject(method = "extractDefaultLabel", at = @At("HEAD"), cancellable = true)
    private void skd$renderThemeLabel(ActiveTextCollector output, CallbackInfo ci) {
        AbstractButton button = (AbstractButton) (Object) this;
        ThemeConfig theme = ThemeManager.activeThemeForScreen(Minecraft.getInstance().gui.screen());
        if (theme == null) return;

        try {
            int color = ThemeRenderer.buttonTextColor(theme, button.isActive());
            Component message = button.getMessage().copy().withStyle(style -> style.withColor(color));
            button.extractScrollingStringOverContents(output, message, 2);
            ci.cancel();
        } catch (Exception e) {
            ThemeManager.logRenderError("AbstractButtonMixin.label", e);
        }
    }
}
