package com.skd.menu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Per-user overrides stored in {@code config/skd_menu/user.json}. Values left blank/absent fall back
 * to {@code menu.json} (theme) or to the theme defaults, so the file stays optional and tolerant of
 * missing fields.
 */
public class UserConfig {
    private static final Logger LOGGER = SkdMenu.LOGGER;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static UserConfig instance;
    private static Path configPath;

    /**
     * Ids of the default buttons built on this Minecraft version, in build order (the {@code friends}
     * button exists on 26.2). The settings UI iterates this list so it never offers a button that is
     * not actually built.
     */
    public static final String[] MAIN_ROW_IDS = {"singleplayer", "multiplayer", "realms"};
    public static final String[] ICON_ROW_IDS = {"friends", "language", "accessibility", "mods"};
    public static final String[] BOTTOM_ROW_IDS = {"options", "quit"};

    /** Prefix used for ids of widgets added to the title screen by other mods. */
    public static final String FOREIGN_PREFIX = "ext:";

    /** A widget discovered on the title screen that SKD Menu does not own (its click action belongs to its mod). */
    public static final class ForeignButton {
        public final String id;
        public final String label;

        public ForeignButton(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    private static final Map<String, ForeignButton> FOREIGN_BUTTONS = new LinkedHashMap<>();

    /** Theme id; blank means "use the theme selected in menu.json". */
    public String theme = "";
    /** Optional http(s) URL used as the themed background; blank means "use the theme background". */
    public String backgroundUrl = "";
    /** When false, the active theme only skins the title screen. */
    public boolean skinAllScreens = true;
    /** Breathing zoom of the background image. */
    public boolean backgroundZoom = true;
    /** Plays the theme's menu music (needs a theme with music and a menu without a world behind). */
    public boolean menuMusic = true;
    /**
     * 0.0-1.0 opacity of the background on the pause menu inside a world; negative means
     * "use the theme's {@code background.pauseAlpha}".
     */
    public float pauseAlpha = -1f;
    /** Per-button overrides (hide / manual position). Absent entries mean "no override". */
    public Map<String, ButtonOverride> buttons = new LinkedHashMap<>();
    /** Key bind section ids (KeyMapping.Category id strings) the user collapsed in the key binds screen. */
    public List<String> collapsedKeyCategories = new ArrayList<>();

    public static UserConfig getInstance() {
        if (instance == null) load();
        return instance;
    }

    public static void load() {
        String previousUrl = instance != null ? instance.backgroundUrl : null;
        configPath = Path.of("config", "skd_menu", "user.json");
        if (Files.exists(configPath)) {
            try (Reader reader = Files.newBufferedReader(configPath)) {
                instance = GSON.fromJson(reader, UserConfig.class);
                LOGGER.info("Loaded user config from {}", configPath);
            } catch (Exception e) {
                LOGGER.error("Failed to load user config, using defaults", e);
                instance = new UserConfig();
            }
        } else {
            instance = new UserConfig();
            save();
        }
        if (instance == null) instance = new UserConfig();
        initDefaults();
        if (previousUrl != null && !Objects.equals(previousUrl, instance.backgroundUrl)) {
            TextureResolver.invalidate(previousUrl);
        }
        ThemeManager.invalidate();
    }

    public static void save() {
        if (instance == null) return;
        if (configPath == null) configPath = Path.of("config", "skd_menu", "user.json");
        try {
            Files.createDirectories(configPath.getParent());
            try (Writer writer = Files.newBufferedWriter(configPath)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to save user config", e);
        }
    }

    private static void initDefaults() {
        if (instance.theme == null) instance.theme = "";
        if (instance.backgroundUrl == null) instance.backgroundUrl = "";
        if (instance.buttons == null) instance.buttons = new LinkedHashMap<>();
        if (instance.collapsedKeyCategories == null) instance.collapsedKeyCategories = new ArrayList<>();
        instance.collapsedKeyCategories.removeIf(Objects::isNull);
        if (Float.isNaN(instance.pauseAlpha) || instance.pauseAlpha > 1f) instance.pauseAlpha = 1f;
        instance.buttons.values().removeIf(Objects::isNull);
    }

    /** True when the given key bind section id was collapsed by the user. */
    public boolean isKeyCategoryCollapsed(String id) {
        return id != null && collapsedKeyCategories != null && collapsedKeyCategories.contains(id);
    }

    /** Collapses or expands a key bind section, keeping the stored list free of duplicates. */
    public void setKeyCategoryCollapsed(String id, boolean collapsed) {
        if (id == null) return;
        if (collapsedKeyCategories == null) collapsedKeyCategories = new ArrayList<>();
        collapsedKeyCategories.remove(id);
        if (collapsed) collapsedKeyCategories.add(id);
    }

    /** The ids of every default button built on this version, in the order the title screen builds them. */
    public static List<String> knownButtonIds() {
        List<String> ids = new ArrayList<>();
        for (String id : MAIN_ROW_IDS) ids.add(id);
        for (String id : ICON_ROW_IDS) ids.add(id);
        for (String id : BOTTOM_ROW_IDS) ids.add(id);
        return ids;
    }

    /** True for ids that describe a widget owned by another mod ({@code ext:} prefix). */
    public static boolean isForeignButton(String id) {
        return id != null && id.startsWith(FOREIGN_PREFIX);
    }

    /** Drops the runtime registry of foreign widgets; called at the start of every title screen init. */
    public static synchronized void clearForeignButtons() {
        FOREIGN_BUTTONS.clear();
    }

    /** Registers a foreign widget discovered on the title screen so the settings/edit UIs can list it. */
    public static synchronized void registerForeignButton(String id, String label) {
        if (id == null || id.isEmpty()) return;
        FOREIGN_BUTTONS.put(id, new ForeignButton(id, label == null ? "" : label));
    }

    /** Snapshot of the foreign widgets currently present on the title screen, in discovery order. */
    public static synchronized List<ForeignButton> foreignButtons() {
        return new ArrayList<>(FOREIGN_BUTTONS.values());
    }

    /** Readable label for a foreign widget id, or {@code null} when it is not registered right now. */
    public static synchronized String foreignButtonLabel(String id) {
        ForeignButton button = FOREIGN_BUTTONS.get(id);
        return button == null ? null : button.label;
    }

    /** Vanilla translation key for each recognized default button id (see TitleScreen/CommonButtons/ModsButton). */
    public static String vanillaKey(String id) {
        return switch (id) {
            case "singleplayer" -> "menu.singleplayer";
            case "multiplayer" -> "menu.multiplayer";
            case "realms" -> "menu.online";
            case "options" -> "menu.options";
            case "quit" -> "menu.quit";
            case "friends" -> "gui.friends.open";
            case "language" -> "options.language";
            case "accessibility" -> "accessibility.onboarding.accessibility.button";
            case "mods" -> "fml.menu.mods";
            default -> id;
        };
    }

    /** Per-button user override: hide it and/or pin its position as a screen percentage. */
    public static class ButtonOverride {
        /** {@code true} = the button is not built at all on the title screen. */
        public boolean hidden = false;
        /** Percentage (0-100) of screen width. {@code -1} = no position override. */
        public float x = -1;
        /** Percentage (0-100) of screen height. {@code -1} = no position override. */
        public float y = -1;

        public ButtonOverride() {}
        public ButtonOverride(boolean hidden, float x, float y) { this.hidden = hidden; this.x = x; this.y = y; }

        public ButtonOverride copy() { return new ButtonOverride(hidden, x, y); }
    }

    /** The stored override for a button id, or {@code null} when the user never touched it. */
    public ButtonOverride buttonOverride(String id) {
        return buttons == null ? null : buttons.get(id);
    }

    /**
     * True when the user asked for this button not to be built. Widgets owned by other mods are hidden by
     * default (until the user turns them on in the settings); SKD's own buttons are shown by default.
     */
    public boolean isButtonHidden(String id) {
        ButtonOverride override = buttonOverride(id);
        if (override == null) return isForeignButton(id);
        return override.hidden;
    }

    /** True when the user pinned a manual position (both coordinates set, not the -1 sentinel). */
    public boolean hasButtonPosition(String id) {
        ButtonOverride override = buttonOverride(id);
        return override != null && override.x >= 0 && override.y >= 0;
    }

    /** Marks a button hidden/shown, creating the override entry if needed. */
    public void setButtonHidden(String id, boolean hidden) {
        ButtonOverride override = buttonOverride(id);
        if (override == null) {
            override = new ButtonOverride();
            buttons.put(id, override);
        }
        override.hidden = hidden;
    }

    /** Pins a manual position (percent of screen), creating the override entry if needed. */
    public void setButtonPosition(String id, float xPercent, float yPercent) {
        ButtonOverride override = buttonOverride(id);
        if (override == null) {
            override = new ButtonOverride();
            buttons.put(id, override);
        }
        override.x = xPercent;
        override.y = yPercent;
        override.hidden = false;
    }

    /** Removes every button override (layout resets to menu.json / automatic). */
    public void clearButtonOverrides() {
        buttons.clear();
    }

    public static Map<String, ButtonOverride> copyButtonMap(Map<String, ButtonOverride> source) {
        Map<String, ButtonOverride> copy = new LinkedHashMap<>();
        if (source != null) {
            for (Map.Entry<String, ButtonOverride> e : source.entrySet()) {
                if (e.getValue() != null) copy.put(e.getKey(), e.getValue().copy());
            }
        }
        return copy;
    }

    /** Normalized theme id taken from this file, or {@code null} when it must come from {@code menu.json}. */
    public String overrideTheme() {
        String value = theme == null ? "" : theme.trim();
        return value.isEmpty() ? null : value;
    }

    /** The configured background URL only when it is a valid http(s) URL; empty otherwise. */
    public String effectiveBackgroundUrl() {
        String value = backgroundUrl == null ? "" : backgroundUrl.trim();
        return TextureResolver.isValidHttpUrl(value) ? value : "";
    }
}
