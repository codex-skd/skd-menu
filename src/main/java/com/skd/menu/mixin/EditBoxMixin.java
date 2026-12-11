package com.skd.menu.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.skd.menu.ThemeConfig;
import com.skd.menu.ThemeManager;
import com.skd.menu.ThemeRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Replaces only the bordered edit-box background sprite; caret/selection/text stay vanilla. */
@Mixin(EditBox.class)
public class EditBoxMixin {
    @Redirect(
        method = "extractWidgetRenderState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"
        )
    )
    private void skd$renderThemeEditBox(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite,
                                        int x, int y, int width, int height) {
        ThemeConfig theme = ThemeManager.activeThemeForScreen(Minecraft.getInstance().gui.screen());
        if (theme == null) {
            graphics.blitSprite(pipeline, sprite, x, y, width, height);
            return;
        }
        try {
            ThemeRenderer.drawPanel(graphics, theme, x, y, width, height);
        } catch (Exception e) {
            ThemeManager.logRenderError("EditBoxMixin", e);
            graphics.blitSprite(pipeline, sprite, x, y, width, height);
        }
    }
}
