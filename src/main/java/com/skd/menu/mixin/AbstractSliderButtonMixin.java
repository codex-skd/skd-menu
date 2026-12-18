package com.skd.menu.mixin;

import com.skd.menu.ThemeConfig;
import com.skd.menu.ThemeManager;
import com.skd.menu.ThemeRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the vanilla slider sprite/handle with the themed track and handle. */
@Mixin(AbstractSliderButton.class)
public class AbstractSliderButtonMixin {
    @Shadow protected double value;

    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void skd$renderThemeSlider(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        AbstractSliderButton slider = (AbstractSliderButton) (Object) this;
        ThemeConfig theme = ThemeManager.activeThemeForScreen(Minecraft.getInstance().gui.screen());
        if (theme == null) return;

        try {
            ThemeRenderer.drawSlider(graphics, theme, slider.getX(), slider.getY(), slider.getWidth(), slider.getHeight(),
                value, slider.isHoveredOrFocused(), slider.isActive(), slider.getMessage());
            ci.cancel();
        } catch (Exception e) {
            ThemeManager.logRenderError("AbstractSliderButtonMixin", e);
        }
    }
}
