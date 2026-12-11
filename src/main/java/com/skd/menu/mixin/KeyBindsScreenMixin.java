package com.skd.menu.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.skd.menu.keybinds.KeyBindsListDuck;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the "Collapse all / Expand all" footer button and routes header clicks/keys to the list mixin. */
@Mixin(KeyBindsScreen.class)
public class KeyBindsScreenMixin {
    @Shadow private KeyBindsList keyBindsList;
    @Shadow private Button resetButton;
    @Unique private Button skd$collapseAllButton;
    @Unique private int skd$footerState = -1;

    @Inject(method = "addFooter", at = @At("HEAD"), cancellable = true)
    private void skd$addFooter(CallbackInfo ci) {
        int buttonWidth = Math.max(50, Math.min(100, (((KeyBindsScreen) (Object) this).width - 16) / 3));
        this.resetButton = Button.builder(Component.translatable("controls.resetAll"), button -> {
            for (KeyMapping key : Minecraft.getInstance().options.keyMappings) {
                key.setToDefault();
            }
            if (this.keyBindsList != null) this.keyBindsList.resetMappingAndUpdateButtons();
        }).width(buttonWidth).build();

        this.skd$collapseAllButton = Button.builder(Component.translatable("skd_menu.controls.collapse_all"),
            button -> this.skd$toggleAll()).width(buttonWidth).build();

        LinearLayout bottomButtons = ((KeyBindsScreen) (Object) this).layout.addToFooter(LinearLayout.horizontal().spacing(8));
        bottomButtons.addChild(this.resetButton);
        bottomButtons.addChild(this.skd$collapseAllButton);
        bottomButtons.addChild(Button.builder(CommonComponents.GUI_DONE, button -> ((KeyBindsScreen) (Object) this).onClose())
            .width(buttonWidth).build());

        this.skd$syncFooterButton();
        ci.cancel();
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void skd$handleHeaderClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (((KeyBindsScreen) (Object) this).selectedKey != null || this.keyBindsList == null) return;
        if (((KeyBindsListDuck) (Object) this.keyBindsList).skd$handleHeaderClick(event.x(), event.y(), event.button())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void skd$handleHeaderKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (((KeyBindsScreen) (Object) this).selectedKey != null || this.keyBindsList == null) return;
        int key = event.key();
        if (key != InputConstants.KEY_RETURN && key != InputConstants.KEY_NUMPADENTER && key != InputConstants.KEY_SPACE) return;
        if (((KeyBindsListDuck) (Object) this.keyBindsList).skd$toggleFocusedHeader()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void skd$updateFooterState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        this.skd$syncFooterButton();
    }

    @Unique
    private void skd$toggleAll() {
        if (this.keyBindsList == null) return;
        ((KeyBindsListDuck) (Object) this.keyBindsList).skd$toggleAllSections();
        this.skd$footerState = -1;
        this.skd$syncFooterButton();
    }

    @Unique
    private void skd$syncFooterButton() {
        if (this.skd$collapseAllButton == null || this.keyBindsList == null) return;
        int state = ((KeyBindsListDuck) (Object) this.keyBindsList).skd$allCollapsed() ? 1 : 0;
        if (state == this.skd$footerState) return;
        this.skd$footerState = state;
        this.skd$collapseAllButton.setMessage(Component.translatable(
            state == 1 ? "skd_menu.controls.expand_all" : "skd_menu.controls.collapse_all"));
    }
}
