package com.skd.menu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import org.slf4j.Logger;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Resolves the theme selected in {@code menu.json} into a {@link ThemeConfig}. User themes
 * ({@code config/skd_menu/themes/<id>/theme.json}) take precedence over bundled ones
 * ({@code assets/skd_menu/themes/<id>/theme.json}). Unknown ids fall back to "exploration".
 */
public final class ThemeManager {
    private static final Logger LOGGER = SkdMenu.LOGGER;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern VALID_ID = Pattern.compile("[a-z0-9_-]+");
    private static final Path USER_THEMES_DIR = Path.of("config", "skd_menu", "themes");

    private static final List<String> KNOWN_BUNDLED_THEMES = List.of("majestic", "warhost", "enchantventure", "settlement");

    private static final Map<String, ThemeConfig> CACHE = new HashMap<>();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Set<String> RENDER_WARNED = ConcurrentHashMap.newKeySet();

    private static String cachedActiveId;
    private static ThemeConfig cachedActive;

    private ThemeManager() {}

    /** Drops all cached themes; called whenever {@code menu.json} is (re)loaded. */
    public static void invalidate() {
        CACHE.clear();
        cachedActiveId = null;
        cachedActive = null;
    }

    /**
     * Theme that should visually style the current menu, or {@code null} when the selected id is
     * {@code custom}/{@code none} (legacy behaviour) or the theme does not enable this screen type.
     */
    public static ThemeConfig activeTheme() {
        MenuConfig config = MenuConfig.getInstance();
        String override = UserConfig.getInstance().overrideTheme();
        String id = normalizeId(override != null ? override : config.theme);
        if (id == null) return null;

        if (id.equals(cachedActiveId)) return cachedActive;

        ThemeConfig theme = load(id);
        if (theme == null) {
            warnOnce("unknown:" + id, "Unknown theme '" + id + "', falling back to '" + ThemeConfig.DEFAULT_ID + "'");
            theme = load(ThemeConfig.DEFAULT_ID);
        }
        if (theme == null) {
            warnOnce("default-missing", "Bundled theme '" + ThemeConfig.DEFAULT_ID + "' is missing, using built-in defaults");
            theme = new ThemeConfig();
            theme.applyDefaults();
        }

        cachedActiveId = id;
        cachedActive = theme;
        return theme;
    }

    /** Whether the legacy menu.json visual fields (background/logos/button images) should be used. */
    public static boolean isLegacyVisuals() {
        return activeTheme() == null;
    }

    public static ThemeConfig activeThemeForScreen(Screen screen) {
        if (screen == null) return null;
        ThemeConfig theme = activeTheme();
        if (theme == null) return null;
        // The settings screen is always themed: it is opened from the title screen and drawn with the theme panel.
        if (screen instanceof SkdSettingsScreen) return theme;
        // user.json can restrict the themed skin to the title screen only.
        if (!(screen instanceof TitleScreen) && !UserConfig.getInstance().skinAllScreens) return null;
        String type = classify(screen);
        // In-game screens (inventory, chat, ...) are left alone; the pause menu and options are menus.
        if (screen.isInGameUi() && !(screen instanceof PauseScreen) && !"options".equals(type)) return null;
        if (!theme.screens.enabled(type)) return null;
        return theme;
    }

    public static boolean isScreenThemed(Screen screen) {
        return activeThemeForScreen(screen) != null;
    }

    public static void logRenderError(String where, Throwable error) {
        if (RENDER_WARNED.add(where)) {
            LOGGER.warn("Theme rendering failed in {}, keeping vanilla rendering", where, error);
        }
    }

    /** Maps a vanilla screen to its {@code screens.*} switch. */
    public static String classify(Screen screen) {
        if (screen instanceof TitleScreen) return "title";
        if (screen instanceof PauseScreen) return "pause";
        String name = screen.getClass().getName();
        if (name.startsWith("net.minecraft.client.gui.screens.worldselection.")) return "singleplayer";
        if (name.startsWith("net.minecraft.client.gui.screens.multiplayer.")) return "multiplayer";
        if (screen instanceof OptionsScreen || name.startsWith("net.minecraft.client.gui.screens.options.")) return "options";
        return "other";
    }

    /** Theme ids discoverable in the bundled assets and in {@code config/skd_menu/themes/}, sorted. */
    public static List<String> availableThemeIds() {
        Set<String> ids = new TreeSet<>();
        ids.add(ThemeConfig.DEFAULT_ID);

        if (Files.isDirectory(USER_THEMES_DIR)) {
            try (Stream<Path> entries = Files.list(USER_THEMES_DIR)) {
                entries.filter(Files::isDirectory)
                    .map(path -> path.getFileName().toString())
                    .filter(id -> VALID_ID.matcher(id).matches())
                    .filter(id -> Files.isRegularFile(USER_THEMES_DIR.resolve(id).resolve("theme.json")))
                    .forEach(ids::add);
            } catch (Exception e) {
                LOGGER.warn("Failed to list user themes", e);
            }
        }

        collectBundledThemeIds(ids);
        return new ArrayList<>(ids);
    }

    /** Display name declared by the theme, or the id itself when it is unknown/legacy. */
    public static String displayName(String id) {
        if (id == null || id.isBlank()) return ThemeConfig.DEFAULT_ID;
        String normalized = id.trim().toLowerCase(Locale.ROOT);
        ThemeConfig theme = load(normalized);
        if (theme != null && theme.name != null && !theme.name.isBlank()) return theme.name;
        return normalized;
    }

    private static void collectBundledThemeIds(Set<String> ids) {
        try {
            URL url = ThemeManager.class.getResource("/assets/" + SkdMenu.MODID + "/themes");
            if (url == null) {
                addKnownBundledThemes(ids);
                return;
            }
            switch (url.getProtocol()) {
                case "jar" -> {
                    JarURLConnection connection = (JarURLConnection) url.openConnection();
                    connection.setUseCaches(false);
                    try (JarFile jar = connection.getJarFile()) {
                        String prefix = "assets/" + SkdMenu.MODID + "/themes/";
                        var entries = jar.entries();
                        while (entries.hasMoreElements()) {
                            JarEntry entry = entries.nextElement();
                            String name = entry.getName();
                            if (!name.startsWith(prefix) || !name.endsWith("/theme.json")) continue;
                            String remainder = name.substring(prefix.length(), name.length() - "/theme.json".length());
                            if (!remainder.isEmpty() && !remainder.contains("/") && VALID_ID.matcher(remainder).matches()) {
                                ids.add(remainder);
                            }
                        }
                    }
                }
                // "file" and any other protocol (e.g. "union" under modlauncher) resolve through the NIO FileSystem API.
                default -> listThemesFromDirectory(url, ids);
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to list bundled themes", e);
        }
        addKnownBundledThemes(ids);
    }

    /** Safety net for when the themes folder cannot be enumerated: fall back to the known bundled theme ids. */
    private static void addKnownBundledThemes(Set<String> ids) {
        if (ids.size() == 1 && ids.contains(ThemeConfig.DEFAULT_ID)) {
            for (String id : KNOWN_BUNDLED_THEMES) {
                if (ThemeManager.class.getResource("/assets/" + SkdMenu.MODID + "/themes/" + id + "/theme.json") != null) {
                    ids.add(id);
                }
            }
        }
    }

    /** Lists theme ids in the directory backing {@code url}, creating a temporary FileSystem for non-installed protocols. */
    private static void listThemesFromDirectory(URL url, Set<String> ids) throws Exception {
        URI uri = url.toURI();
        FileSystem created = null;
        try {
            Path resolved;
            try {
                resolved = Path.of(uri);
            } catch (FileSystemNotFoundException e) {
                created = FileSystems.newFileSystem(uri, Map.of());
                resolved = Path.of(uri);
            }
            final Path dir = resolved;
            if (!Files.isDirectory(dir)) return;
            try (Stream<Path> entries = Files.list(dir)) {
                entries.filter(Files::isDirectory)
                    .map(path -> path.getFileName().toString())
                    .filter(id -> VALID_ID.matcher(id).matches())
                    .filter(id -> Files.isRegularFile(dir.resolve(id).resolve("theme.json")))
                    .forEach(ids::add);
            }
        } finally {
            if (created != null) created.close();
        }
    }

    /** {@code null} for the legacy modes ("custom"/"none"), the normalized id otherwise. */
    private static String normalizeId(String raw) {
        String id = (raw == null || raw.isBlank()) ? ThemeConfig.DEFAULT_ID : raw.trim().toLowerCase(Locale.ROOT);
        if (id.equals("custom") || id.equals("none")) return null;
        return id;
    }

    private static ThemeConfig load(String id) {
        ThemeConfig cached = CACHE.get(id);
        if (cached != null) return cached;

        ThemeConfig theme = null;
        if (VALID_ID.matcher(id).matches()) {
            Path dir = USER_THEMES_DIR.resolve(id);
            Path file = dir.resolve("theme.json");
            if (Files.isRegularFile(file)) {
                try (InputStream is = Files.newInputStream(file)) {
                    theme = read(is, id, dir, true);
                } catch (Exception e) {
                    LOGGER.warn("Failed to read user theme '{}' from {}", id, file, e);
                }
            }
        }
        if (theme == null && VALID_ID.matcher(id).matches()) {
            String resource = "/assets/" + SkdMenu.MODID + "/themes/" + id + "/theme.json";
            try (InputStream is = ThemeManager.class.getResourceAsStream(resource)) {
                if (is != null) theme = read(is, id, null, false);
            } catch (Exception e) {
                LOGGER.warn("Failed to read bundled theme '{}'", id, e);
            }
        }
        if (theme != null) CACHE.put(id, theme);
        return theme;
    }

    private static ThemeConfig read(InputStream is, String requestedId, Path baseDir, boolean userTheme) {
        if (is == null) return null;
        try (Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            ThemeConfig theme = GSON.fromJson(reader, ThemeConfig.class);
            if (theme == null) return null;
            theme.applyDefaults();
            resolveImages(theme, requestedId, baseDir, userTheme);
            return theme;
        } catch (Exception e) {
            warnOnce("bad:" + requestedId, "Failed to parse theme '" + requestedId + "', falling back to '" + ThemeConfig.DEFAULT_ID + "'");
            LOGGER.debug("Theme parse details for {}", requestedId, e);
            return null;
        }
    }

    /**
     * Turns theme-relative texture references into something {@link TextureResolver} understands:
     * user themes become absolute filesystem paths, bundled themes become mod asset identifiers.
     * Absolute paths, URLs and already-qualified identifiers are left untouched.
     */
    private static void resolveImages(ThemeConfig theme, String id, Path baseDir, boolean userTheme) {
        ThemeConfig.Background bg = theme.background;
        bg.image = resolveRef(bg.image, id, baseDir, userTheme);
        theme.logos.topLeft.image = resolveRef(theme.logos.topLeft.image, id, baseDir, userTheme);
        theme.logos.topRight.image = resolveRef(theme.logos.topRight.image, id, baseDir, userTheme);
        ThemeConfig.Sprites sprites = theme.buttons.sprites;
        sprites.normal = resolveRef(sprites.normal, id, baseDir, userTheme);
        sprites.hover = resolveRef(sprites.hover, id, baseDir, userTheme);
        sprites.pressed = resolveRef(sprites.pressed, id, baseDir, userTheme);
        sprites.disabled = resolveRef(sprites.disabled, id, baseDir, userTheme);
        theme.panels.sprite = resolveRef(theme.panels.sprite, id, baseDir, userTheme);
    }

    private static String resolveRef(String ref, String id, Path baseDir, boolean userTheme) {
        if (ref == null || ref.isBlank()) return ref;
        String value = ref.trim();
        if (value.startsWith("http://") || value.startsWith("https://")) return value;
        if (value.contains(":")) return value;

        Path path;
        try {
            path = Path.of(value);
        } catch (Exception e) {
            return value;
        }
        if (path.isAbsolute()) return value;

        if (userTheme && baseDir != null) {
            Path resolved = baseDir.resolve(value).normalize();
            return Files.exists(resolved) ? resolved.toString() : value;
        }
        return SkdMenu.MODID + ":themes/" + id + "/" + value.replace('\\', '/');
    }

    private static void warnOnce(String key, String message) {
        if (WARNED.add(key)) LOGGER.warn(message);
    }
}
