package com.skd.menu.mixin;

import com.skd.menu.UserConfig;
import com.skd.menu.keybinds.KeyBindsListDuck;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reorders the vanilla key bind list (every section, and every key inside it, alphabetically) and
 * makes every section header collapsible. Collapsed key rows are kept in {@link #skd$allEntries} so they
 * can still be refreshed and checked for conflicts, but are removed from the visible list.
 */
@Mixin(KeyBindsList.class)
public class KeyBindsListMixin implements KeyBindsListDuck {
    @Unique private List<KeyBindsList.Entry> skd$allEntries = new ArrayList<>();
    @Unique private List<KeyMapping.Category> skd$sectionOrder = new ArrayList<>();
    @Unique private Map<KeyMapping.Category, KeyBindsList.CategoryEntry> skd$headers = new LinkedHashMap<>();
    @Unique private Map<KeyBindsList.Entry, KeyMapping.Category> skd$entryCategories = new LinkedHashMap<>();
    @Unique private Map<KeyMapping.Category, List<KeyMapping>> skd$sectionKeys = new LinkedHashMap<>();

    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/util/Arrays;sort([Ljava/lang/Object;)V"))
    private static void skd$sortKeyMappings(Object[] keyMappings) {
        Arrays.sort((KeyMapping[]) keyMappings, skd$keyComparator());
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void skd$initSections(KeyBindsScreen keyBindsScreen, Minecraft minecraft, CallbackInfo ci) {
        this.skd$allEntries.addAll(this.skd$self().children());
        this.skd$indexSections();
        this.skd$applyVisibility(null);
    }

    @Inject(method = "refreshEntries", at = @At("TAIL"))
    private void skd$refreshAllEntries(CallbackInfo ci) {
        for (KeyBindsList.Entry entry : this.skd$allEntries) {
            if (entry instanceof KeyBindsList.KeyEntry) {
                entry.refreshEntry();
            }
        }
        this.skd$updateHeaderMessages();
    }

    @Override
    public boolean skd$handleHeaderClick(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        KeyBindsList self = this.skd$self();
        if (mouseX < self.getX() || mouseX >= self.getRight() || mouseY < self.getY() || mouseY >= self.getBottom()) return false;
        for (KeyBindsList.Entry entry : self.children()) {
            if (entry instanceof KeyBindsList.CategoryEntry header && entry.isMouseOver(mouseX, mouseY)) {
                KeyMapping.Category category = this.skd$entryCategories.get(entry);
                if (category != null) {
                    this.skd$toggleCategory(category, header);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean skd$toggleFocusedHeader() {
        KeyBindsList.Entry focused = this.skd$self().getFocused();
        if (!(focused instanceof KeyBindsList.CategoryEntry header)) return false;
        KeyMapping.Category category = this.skd$entryCategories.get(header);
        if (category == null) return false;
        this.skd$toggleCategory(category, header);
        return true;
    }

    @Override
    public void skd$toggleAllSections() {
        UserConfig config = UserConfig.getInstance();
        if (config.collapsedKeyCategories == null) config.collapsedKeyCategories = new ArrayList<>();
        if (this.skd$allCollapsed()) {
            config.collapsedKeyCategories.clear();
        } else {
            for (KeyMapping.Category category : this.skd$sectionOrder) {
                String id = category.id().toString();
                if (!config.collapsedKeyCategories.contains(id)) config.collapsedKeyCategories.add(id);
            }
        }
        UserConfig.save();
        this.skd$applyVisibility(null);
    }

    @Override
    public boolean skd$allCollapsed() {
        if (this.skd$sectionOrder.isEmpty()) return false;
        for (KeyMapping.Category category : this.skd$sectionOrder) {
            if (!this.skd$isCollapsed(category)) return false;
        }
        return true;
    }

    @Unique
    private void skd$toggleCategory(KeyMapping.Category category, KeyBindsList.CategoryEntry header) {
        String id = category.id().toString();
        UserConfig config = UserConfig.getInstance();
        config.setKeyCategoryCollapsed(id, !config.isKeyCategoryCollapsed(id));
        UserConfig.save();
        this.skd$applyVisibility(header);
    }

    @Unique
    private boolean skd$isCollapsed(KeyMapping.Category category) {
        return UserConfig.getInstance().isKeyCategoryCollapsed(category.id().toString());
    }

    /** Maps every section header to its category and groups the key rows (and their mappings) per section. */
    @Unique
    private void skd$indexSections() {
        KeyBindsList.CategoryEntry pendingHeader = null;
        for (KeyBindsList.Entry entry : this.skd$allEntries) {
            if (entry instanceof KeyBindsList.CategoryEntry header) {
                pendingHeader = header;
            } else if (entry instanceof KeyBindsList.KeyEntry) {
                KeyMapping key = ((KeyBindsKeyEntryAccessor) entry).skd$getKey();
                KeyMapping.Category category = key.getCategory();
                if (pendingHeader != null) {
                    this.skd$headers.put(category, pendingHeader);
                    this.skd$entryCategories.put(pendingHeader, category);
                    this.skd$sectionOrder.add(category);
                    pendingHeader = null;
                }
                this.skd$entryCategories.put(entry, category);
                this.skd$sectionKeys.computeIfAbsent(category, ignored -> new ArrayList<>()).add(key);
            }
        }
    }

    /** Rebuilds the visible entry list from all entries according to the persisted collapsed sections. */
    @Unique
    private void skd$applyVisibility(KeyBindsList.CategoryEntry keepVisible) {
        List<KeyBindsList.Entry> visible = new ArrayList<>(this.skd$allEntries.size());
        for (KeyBindsList.Entry entry : this.skd$allEntries) {
            KeyMapping.Category category = this.skd$entryCategories.get(entry);
            if (category != null && this.skd$isCollapsed(category) && entry instanceof KeyBindsList.KeyEntry) continue;
            visible.add(entry);
        }
        this.skd$self().replaceEntries(visible);
        this.skd$self().refreshScrollAmount();
        if (keepVisible != null && visible.contains(keepVisible)) {
            this.skd$ensureVisible(keepVisible);
        }
        this.skd$updateHeaderMessages();
    }

    /** Scrolls just enough to keep the given header on screen (no jump to the top). */
    @Unique
    private void skd$ensureVisible(KeyBindsList.Entry entry) {
        KeyBindsList self = this.skd$self();
        int contentTop = self.getY() + 2;
        int contentBottom = self.getBottom();
        int entryTop = entry.getY();
        int entryBottom = entry.getY() + entry.getHeight();
        if (entryTop < contentTop) {
            self.setScrollAmount(self.scrollAmount() - (contentTop - entryTop));
        } else if (entryBottom > contentBottom) {
            self.setScrollAmount(self.scrollAmount() + (entryBottom - contentBottom));
        }
    }

    @Unique
    private KeyBindsList skd$self() {
        return (KeyBindsList) (Object) this;
    }

    /** Updates each header label with its expand/collapse arrow and red colour for hidden conflicts. */
    @Unique
    private void skd$updateHeaderMessages() {
        for (Map.Entry<KeyMapping.Category, KeyBindsList.CategoryEntry> e : this.skd$headers.entrySet()) {
            KeyMapping.Category category = e.getKey();
            boolean collapsed = this.skd$isCollapsed(category);
            MutableComponent text = Component.literal(collapsed ? "\u25B6 " : "\u25BC ").append(category.label());
            if (collapsed && this.skd$sectionHasConflict(category)) {
                text = text.withStyle(ChatFormatting.RED);
            }
            ((KeyBindsCategoryEntryAccessor) e.getValue()).skd$getCategoryName().setMessage(text);
        }
    }

    /** Same conflict test as vanilla {@code KeyEntry.refreshEntry}, applied to a whole hidden section. */
    @Unique
    private boolean skd$sectionHasConflict(KeyMapping.Category category) {
        List<KeyMapping> keys = this.skd$sectionKeys.get(category);
        if (keys == null || keys.isEmpty()) return false;
        KeyMapping[] allKeys = Minecraft.getInstance().options.keyMappings;
        for (KeyMapping key : keys) {
            if (key.isUnbound()) continue;
            for (KeyMapping other : allKeys) {
                if ((other != key && key.same(other)) || other.hasKeyModifierConflict(key)) return true;
            }
        }
        return false;
    }

    @Unique
    private static Comparator<KeyMapping> skd$keyComparator() {
        Comparator<String> text = skd$textComparator();
        return (a, b) -> {
            int byCategory = skd$compareCategories(a.getCategory(), b.getCategory(), text);
            if (byCategory != 0) return byCategory;
            int byName = text.compare(a.getDisplayName().getString(), b.getDisplayName().getString());
            return byName != 0 ? byName : a.getName().compareTo(b.getName());
        };
    }

    @Unique
    private static int skd$compareCategories(KeyMapping.Category a, KeyMapping.Category b, Comparator<String> text) {
        if (a == b) return 0;
        int byLabel = text.compare(a.label().getString(), b.label().getString());
        return byLabel != 0 ? byLabel : a.id().toString().compareTo(b.id().toString());
    }

    /** Locale-aware, case- and accent-insensitive text comparison for the current game language. */
    @Unique
    private static Comparator<String> skd$textComparator() {
        Locale locale = Locale.ROOT;
        try {
            Locale gameLocale = Minecraft.getInstance().getLanguageManager().getJavaLocale();
            if (gameLocale != null) locale = gameLocale;
        } catch (Throwable ignored) {
        }
        try {
            Collator collator = Collator.getInstance(locale);
            collator.setStrength(Collator.PRIMARY);
            return collator::compare;
        } catch (Throwable ignored) {
            return String.CASE_INSENSITIVE_ORDER;
        }
    }
}
