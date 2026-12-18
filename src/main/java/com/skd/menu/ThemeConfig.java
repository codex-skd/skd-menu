package com.skd.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Closed, data-only theme package loaded from {@code theme.json} (bundled under
 * {@code assets/skd_menu/themes/<id>/} or user-provided under {@code config/skd_menu/themes/<id>/}).
 * Missing fields keep the defaults declared here, so partial theme files are valid.
 */
public class ThemeConfig {
    public static final String DEFAULT_ID = "exploration";

    public String id = DEFAULT_ID;
    public String name = "Exploration";
    public Palette palette = new Palette();
    public Background background = new Background();
    public MenuConfig.LogosConfig logos = new MenuConfig.LogosConfig();
    public Buttons buttons = new Buttons();
    public Panels panels = new Panels();
    public Screens screens = new Screens();
    public Music music = new Music();

    /** Fills in any null top-level or nested object produced by a partial/invalid theme file. */
    public void applyDefaults() {
        if (id == null || id.isBlank()) id = DEFAULT_ID;
        if (name == null || name.isBlank()) name = id;
        if (palette == null) palette = new Palette();
        if (background == null) background = new Background();
        if (logos == null) logos = new MenuConfig.LogosConfig();
        if (logos.topLeft == null) logos.topLeft = new MenuConfig.LogosConfig().topLeft;
        if (logos.topRight == null) logos.topRight = new MenuConfig.LogosConfig().topRight;
        if (buttons == null) buttons = new Buttons();
        if (buttons.sprites == null) buttons.sprites = new Sprites();
        if (buttons.nineSlice == null) buttons.nineSlice = new NineSlice();
        if (panels == null) panels = new Panels();
        if (panels.nineSlice == null) panels.nineSlice = new NineSlice();
        if (screens == null) screens = new Screens();
        if (music == null) music = new Music();
        if (music.tracks == null) music.tracks = new ArrayList<>();
        if (music.screens == null) music.screens = new ArrayList<>();
        if (background.effect == null) background.effect = new Effect();
    }

    /** ARGB hex strings ({@code #RGB}, {@code #RRGGBB} or {@code #AARRGGBB}); alpha defaults to opaque. */
    public static class Palette {
        public String accent = "#d9a441";
        public String accentBright = "#e8c06a";
        public String accentDeep = "#a87b2e";
        public String glow = "#2dd4bf";
        public String glowDark = "#0b5c56";
        public String glowDeep = "#0e8f86";
        public String text = "#f2ead7";
        public String textDim = "#c9bd9e";
        public String textMuted = "#8f866f";
        public String panel = "#211e18";
        public String panelDeep = "#171410";
        public String panelBorder = "#a87b2e";
        public String buttonNormal = "#26221a";
        public String buttonHover = "#302a20";
        public String buttonPressed = "#141210";
        public String buttonDisabled = "#1c1a16";
        public String amber = "#ffb35c";

        public int accent() { return color(accent, 0xFFD9A441); }
        public int accentBright() { return color(accentBright, 0xFFE8C06A); }
        public int accentDeep() { return color(accentDeep, 0xFFA87B2E); }
        public int glow() { return color(glow, 0xFF2DD4BF); }
        public int glowDark() { return color(glowDark, 0xFF0B5C56); }
        public int glowDeep() { return color(glowDeep, 0xFF0E8F86); }
        public int text() { return color(text, 0xFFF2EAD7); }
        public int textDim() { return color(textDim, 0xFFC9BD9E); }
        public int textMuted() { return color(textMuted, 0xFF8F866F); }
        public int panel() { return color(panel, 0xFF211E18); }
        public int panelDeep() { return color(panelDeep, 0xFF171410); }
        public int panelBorder() { return color(panelBorder, 0xFFA87B2E); }
        public int buttonNormal() { return color(buttonNormal, 0xFF26221A); }
        public int buttonHover() { return color(buttonHover, 0xFF302A20); }
        public int buttonPressed() { return color(buttonPressed, 0xFF141210); }
        public int buttonDisabled() { return color(buttonDisabled, 0xFF1C1A16); }
        public int amber() { return color(amber, 0xFFFFB35C); }
    }

    public static class Background {
        public String type = "image";
        public String image = "skd_menu:textures/gui/bg_exploration.png";
        public String fit = "cover";
        public Effect effect = new Effect();
        /** Optional ARGB overlay drawn on top of the image (e.g. {@code "#40000000"} to darken). */
        public String overlay = "";
        /** Opacity (0.0 invisible .. 1.0 opaque) of the background on the pause menu while inside a world, so the game shows through. */
        public float pauseAlpha = 0.25f;
    }

    public static class Effect {
        public String type = "zoom";
        public int durationMs = 20000;
        public float minScale = 1.0f;
        public float maxScale = 1.15f;
    }

    public static class Buttons {
        public Sprites sprites = new Sprites();
        public NineSlice nineSlice = new NineSlice();
        /** ARGB override for labels; empty means {@link Palette#text()}. */
        public String textColor = "";
        public boolean hoverGlow = true;
    }

    public static class Sprites {
        public String normal = "";
        public String hover = "";
        public String pressed = "";
        public String disabled = "";
    }

    public static class NineSlice {
        public int left = 4;
        public int top = 4;
        public int right = 4;
        public int bottom = 4;
    }

    public static class Panels {
        public String sprite = "";
        public NineSlice nineSlice = new NineSlice();
        /** Empty means {@link Palette#panel()}. */
        public String fillColor = "";
        /** Empty means {@link Palette#panelBorder()}. */
        public String borderColor = "";
    }

    public static class Screens {
        public boolean title = true;
        public boolean options = true;
        public boolean singleplayer = true;
        public boolean multiplayer = true;
        public boolean pause = true;
        public boolean other = false;

        public boolean enabled(String type) {
            return switch (type == null ? "" : type.toLowerCase(Locale.ROOT)) {
                case "title" -> title;
                case "options" -> options;
                case "singleplayer" -> singleplayer;
                case "multiplayer" -> multiplayer;
                case "pause" -> pause;
                default -> other;
            };
        }
    }

    /** Menu music: played by {@link MenuMusic} on the screens listed in {@code screens}. {@code tracks} are sound event ids. */
    public static class Music {
        public List<String> tracks = new ArrayList<>();
        public float volume = 1.0f;
        public List<String> screens = new ArrayList<>();
    }

    /**
     * Parses {@code #RGB}, {@code #RRGGBB}, {@code #AARRGGBB} or the same without {@code #}.
     * Returns {@code fallback} for blank/invalid input.
     */
    public static int color(String value, int fallback) {
        if (value == null) return fallback;
        String s = value.trim();
        if (s.isEmpty()) return fallback;
        if (s.startsWith("#")) s = s.substring(1);
        if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
        // Expand CSS-style shorthand (#RGB / #ARGB).
        if (s.length() == 3 || s.length() == 4) {
            StringBuilder expanded = new StringBuilder(s.length() * 2);
            for (int i = 0; i < s.length(); i++) expanded.append(s.charAt(i)).append(s.charAt(i));
            s = expanded.toString();
        }
        try {
            long parsed = Long.parseLong(s, 16);
            if (s.length() <= 6) parsed |= 0xFF000000L;
            return (int) parsed;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
