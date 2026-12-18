package com.skd.menu.mixin;

import net.minecraft.client.gui.components.FocusableTextWidget;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the label widget of vanilla key bind section headers so its text can be updated. */
@Mixin(KeyBindsList.CategoryEntry.class)
public interface KeyBindsCategoryEntryAccessor {
    @Accessor("categoryName")
    FocusableTextWidget skd$getCategoryName();
}
