package com.skd.menu.keybinds;

/**
 * Bridge between the Key Binds screen mixin (footer/keyboard handling) and the list mixin
 * (collapsible sections). Implemented on {@code KeyBindsList} at runtime by the list mixin.
 */
public interface KeyBindsListDuck {
    /** Toggles the section header under the given mouse position. Returns true when a header was hit. */
    boolean skd$handleHeaderClick(double mouseX, double mouseY, int button);

    /** Toggles the currently focused section header. Returns true when a header was focused. */
    boolean skd$toggleFocusedHeader();

    /** Collapses every section, or expands every section when they are already all collapsed. */
    void skd$toggleAllSections();

    /** True when the list has sections and every one of them is collapsed. */
    boolean skd$allCollapsed();
}
