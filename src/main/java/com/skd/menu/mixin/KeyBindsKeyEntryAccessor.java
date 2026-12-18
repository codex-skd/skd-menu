package com.skd.menu.mixin;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the key mapping of vanilla key bind rows so the list mixin can group them per section. */
@Mixin(KeyBindsList.KeyEntry.class)
public interface KeyBindsKeyEntryAccessor {
    @Accessor("key")
    KeyMapping skd$getKey();
}
