package com.skd.menu.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.realmsclient.RealmsMainScreen;
import com.skd.menu.ButtonLayout;
import com.skd.menu.Config;
import com.skd.menu.ForeignWidgets;
import com.skd.menu.MenuConfig;
import com.skd.menu.SkdSettingsScreen;
import com.skd.menu.TextureResolver;
import com.skd.menu.ThemeConfig;
import com.skd.menu.ThemeManager;
import com.skd.menu.ThemeRenderer;
import com.skd.menu.UserConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.gui.modlist.ModListScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.*;

@Mixin(TitleScreen.class)
public class TitleScreenMixin {
    @Unique private static final Identifier[] PANORAMA_PATHS = new Identifier[]{
        Identifier.parse("textures/gui/title/background/panorama_0.png"),
        Identifier.parse("textures/gui/title/background/panorama_1.png"),
        Identifier.parse("textures/gui/title/background/panorama_2.png"),
        Identifier.parse("textures/gui/title/background/panorama_3.png"),
        Identifier.parse("textures/gui/title/background/panorama_4.png"),
        Identifier.parse("textures/gui/title/background/panorama_5.png")
    };
    @Unique private long animationStartTime = 0;
    @Unique private Map<AbstractWidget, MenuConfig.Position> animatedWidgets;
    /** Widgets whose position comes from a user.json override; separateButtons must never move these. */
    @Unique private Map<AbstractWidget, String> builtWidgetIds;
    /**
     * Minimum allowed button width in pixels. A narrower button forces vanilla's label to switch to
     * horizontal auto-scrolling, whose clipping scissor rectangle can end up out of the render area
     * (especially combined with the slide-in button animation) and crash the game with an
     * IllegalArgumentException in GuiRenderer.enableScissor.
     */
    @Unique private static final int MIN_BUTTON_WIDTH = 20;
    /** Target of the web-link button below the settings logo. */

    @Inject(method = "init()V", at = @At("TAIL"))
    private void onInit(CallbackInfo ci) {
        if (!Config.ENABLE_MOD.getAsBoolean()) return;
        if (Config.RELOAD_JSON_ON_TITLE.getAsBoolean()) {
            MenuConfig.load();
            UserConfig.load();
        }

        MenuConfig config = MenuConfig.getInstance();
        TitleScreen screen = (TitleScreen)(Object)this;
        int width = screen.width;
        int height = screen.height;

        loadCustomPanoramaTextures(config);
        animatedWidgets = new HashMap<>();
        builtWidgetIds = new HashMap<>();
        ButtonLayout.clear();
        ForeignWidgets.begin(screen);

        List<AbstractWidget> vanillaWidgets = new ArrayList<>();
        for (Renderable r : screen.renderables) {
            if (r instanceof AbstractWidget w) vanillaWidgets.add(w);
        }
        hideVanillaWidgets(vanillaWidgets);
        ForeignWidgets.collect(screen);

        createDefaultButtons(config, screen, width, height);
        addCustomButtons(config, width, height);

        List<AbstractWidget> finalWidgets = new ArrayList<>();
        for (Renderable r : screen.renderables) {
            if (r instanceof AbstractWidget w) finalWidgets.add(w);
        }
        try {
            separateButtons(finalWidgets, width, height);
        } catch (Exception e) {
            ThemeManager.logRenderError("TitleScreenMixin.separateButtons", e);
        }
        for (Map.Entry<AbstractWidget, String> e : builtWidgetIds.entrySet()) {
            AbstractWidget w = e.getKey();
            ButtonLayout.sync(e.getValue(), w.getX(), w.getY(), w.getWidth(), w.getHeight());
        }
        setupButtonAnimation(config, finalWidgets);
        addSettingsLogoButton(screen);
        ForeignWidgets.snapshot(screen);
    }

    /**
     * Responsive pass for small windows: positions are percentages but widths are fixed pixels, so in a
     * small window buttons end up touching or overlapping. Caps each width to half the screen and moves
     * any button that is closer than {@link #BUTTON_GAP} to an earlier one (sorted top-to-bottom, then
     * left-to-right) down, or up if there is no room below, keeping everything on-screen. Nothing moves
     * when the buttons already have room.
     */
    @Unique
    private void separateButtons(List<AbstractWidget> widgets, int screenWidth, int screenHeight) {
        List<AbstractWidget> buttons = new ArrayList<>();
        List<AbstractWidget> movable = new ArrayList<>();
        for (AbstractWidget w : widgets) {
            if (!(w.visible && w instanceof Button)) continue;
            String id = builtWidgetIds.get(w);
            if (id != null && UserConfig.getInstance().hasButtonPosition(id)) {
                // Manually positioned by the user: only kept on-screen, never relocated.
                w.setX(clampOnScreen(w.getX(), w.getWidth(), screenWidth));
                w.setY(clampOnScreen(w.getY(), w.getHeight(), screenHeight));
                buttons.add(w);
            } else {
                movable.add(w);
            }
        }
        if (buttons.size() + movable.size() < 2) return;

        int maxWidth = Math.max(MIN_BUTTON_WIDTH, screenWidth / 2);
        for (AbstractWidget w : movable) {
            if (w.getWidth() > maxWidth) w.setWidth(maxWidth);
            w.setX(clampOnScreen(w.getX(), w.getWidth(), screenWidth));
            w.setY(clampOnScreen(w.getY(), w.getHeight(), screenHeight));
        }

        movable.sort(Comparator.<AbstractWidget>comparingInt(AbstractWidget::getY).thenComparingInt(AbstractWidget::getX));
        List<AbstractWidget> placed = new ArrayList<>(buttons);
        for (AbstractWidget w : movable) {
            for (int pass = 0; pass < 24; pass++) {
                AbstractWidget hit = null;
                for (AbstractWidget p : placed) {
                    if (tooClose(w, p)) { hit = p; break; }
                }
                if (hit == null) break;
                int down = hit.getY() + hit.getHeight() + BUTTON_GAP;
                if (down + w.getHeight() <= screenHeight) {
                    w.setY(down);
                } else {
                    int up = hit.getY() - BUTTON_GAP - w.getHeight();
                    if (up >= 0) w.setY(up);
                    else break; // no vertical room at all: leave it, the window is tiny
                }
            }
            placed.add(w);
        }
    }

    @Unique private static final int BUTTON_GAP = 4;

    /** True when the two widgets overlap or are closer than the gap on both axes. */
    @Unique
    private static boolean tooClose(AbstractWidget a, AbstractWidget b) {
        boolean xNear = a.getX() < b.getX() + b.getWidth() + BUTTON_GAP && b.getX() < a.getX() + a.getWidth() + BUTTON_GAP;
        boolean yNear = a.getY() < b.getY() + b.getHeight() + BUTTON_GAP && b.getY() < a.getY() + a.getHeight() + BUTTON_GAP;
        return xNear && yNear;
    }

    /** Computes where the theme's top-right logo is drawn: {x, y, width, height} in pixels. */
    @Unique
    private static int[] logoPlacement(TitleScreen screen, MenuConfig.LogoConfig logo) {
        TextureResolver.resolve(logo.image);
        int height = logo.height > 0 ? logo.height : 48;
        int width = logo.width;
        if (width <= 0) {
            int[] dims = TextureResolver.dimensions(logo.image);
            width = (dims != null && dims[1] > 0) ? Math.round(height * (dims[0] / (float) dims[1])) : height;
        }
        int y = (logo.y == -1) ? 10 : percentToPixels(logo.y, screen.height);
        int x = (logo.x == -1) ? screen.width - width - 10 : percentToPixels(logo.x, screen.width);
        return new int[]{x, y, width, height};
    }

    /** Makes the theme's top-right logo a clickable, glowing entry point to the SKD settings screen. */
    @Unique
    private void addSettingsLogoButton(TitleScreen screen) {
        int[] place = settingsLogoPlacement(screen);
        if (place == null) return;

        LogoButton button = new LogoButton(place[0], place[1], Math.max(MIN_BUTTON_WIDTH, place[2]), Math.max(MIN_BUTTON_WIDTH, place[3]),
            ThemeManager.activeThemeForScreen(screen),
            () -> Minecraft.getInstance().setScreenAndShow(new SkdSettingsScreen(screen)));
        button.setTooltip(Tooltip.create(Component.translatable("skd_menu.settings.open")));
        ((ScreenInvoker)(Object) screen).invokeAddRenderableWidget(button);
    }

    /** Placement of the top-right logo, or {@code null} when there is no themed settings entry point. */
    @Unique
    private static int[] settingsLogoPlacement(TitleScreen screen) {
        ThemeConfig theme = ThemeManager.activeThemeForScreen(screen);
        if (theme == null || theme.logos == null) return null;
        MenuConfig.LogoConfig logo = theme.logos.topRight;
        if (logo == null || !logo.enabled || logo.image == null || logo.image.isEmpty()) return null;
        return logoPlacement(screen, logo);
    }

    /** Invisible click target over the top-right logo: only draws the theme glow on hover/focus. */
    private static class LogoButton extends AbstractWidget {
        private final ThemeConfig theme;
        private final Runnable onPress;

        LogoButton(int x, int y, int width, int height, ThemeConfig theme, Runnable onPress) {
            super(x, y, width, height, Component.translatable("skd_menu.settings.open"));
            this.theme = theme;
            this.onPress = onPress;
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            playButtonClickSound(Minecraft.getInstance().getSoundManager());
            onPress.run();
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            if (!isHoveredOrFocused()) return;
            try {
                int glow = (0xCC << 24) | (theme.palette.glow() & 0x00FFFFFF);
                graphics.outline(getX(), getY(), getWidth(), getHeight(), glow);
            } catch (Exception e) {
                ThemeManager.logRenderError("TitleScreenMixin.logo", e);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /**
     * Hides every vanilla menu button (Singleplayer/Multiplayer/Realms/Options/Quit as {@link Button},
     * Mods/Friends/Language/Accessibility as {@link SpriteIconButton}) unconditionally, by class rather
     * than by matching their (locale-dependent) rendered text. {@link #createDefaultButtons} then adds
     * our own equivalents built from Minecraft's translation keys, which works in any language.
     */
    @Unique
    private void hideVanillaWidgets(List<AbstractWidget> widgets) {
        for (AbstractWidget w : widgets) {
            if (w instanceof Button || w instanceof SpriteIconButton) w.visible = false;
        }
    }

    @Unique
    private void createDefaultButtons(MenuConfig config, TitleScreen screen, int width, int height) {
        List<MenuConfig.DefaultButton> defaults = config.buttons.defaults;
        if (defaults == null || defaults.isEmpty()) return;

        Map<String, MenuConfig.DefaultButton> btnMap = new HashMap<>();
        for (MenuConfig.DefaultButton db : defaults) {
            btnMap.put(db.id.toLowerCase(), db);
        }

        Minecraft mc = Minecraft.getInstance();
        int centerX = width / 2;
        int centerY = height / 4;
        int baseY = centerY + 48;
        int gap = 24;
        int idx = 0;

        for (String id : UserConfig.MAIN_ROW_IDS) {
            idx = addDefaultButton(config, btnMap, screen, mc, id, 200, width, height, centerX, baseY, gap, idx);
        }
        idx = addIconRowButtons(config, btnMap, screen, mc, width, height, centerX, baseY, gap, idx);
        for (String id : UserConfig.BOTTOM_ROW_IDS) {
            idx = addDefaultButton(config, btnMap, screen, mc, id, 98, width, height, centerX, baseY, gap, idx);
        }
    }

    /** Converts a percentage (0-100) of a screen dimension into pixels, so fixed positions stay proportional on resize. */
    @Unique
    private static int percentToPixels(float percent, int total) {
        return Math.round(percent / 100f * total);
    }

    /** Keeps a widget's resting position fully on-screen, in case an out-of-[0,100] percentage was configured. */
    @Unique
    private static int clampOnScreen(int pos, int size, int screenTotal) {
        return Math.max(0, Math.min(pos, Math.max(0, screenTotal - size)));
    }

    @Unique
    private int addDefaultButton(MenuConfig config, Map<String, MenuConfig.DefaultButton> btnMap, TitleScreen screen, Minecraft mc,
                                  String id, int defaultWidth, int screenWidth, int screenHeight, int centerX, int baseY, int gap, int idx) {
        MenuConfig.DefaultButton cfg = btnMap.get(id);
        if ((cfg != null && cfg.hide) || UserConfig.getInstance().isButtonHidden(id)) return idx;

        int w = (cfg != null && cfg.width != -1) ? cfg.width : defaultWidth;
        int bx = (cfg != null && cfg.x != -1) ? percentToPixels(cfg.x, screenWidth) : centerX - w / 2;
        int by = (cfg != null && cfg.y != -1) ? percentToPixels(cfg.y, screenHeight) : baseY + gap * idx;
        addBuiltButton(config, screen, mc, id, cfg, bx, by, w);
        return idx + 1;
    }

    /** Lays out Friends/Language/Accessibility/Mods as a single horizontal row, centered, reserving one row slot. */
    @Unique
    private int addIconRowButtons(MenuConfig config, Map<String, MenuConfig.DefaultButton> btnMap, TitleScreen screen, Minecraft mc,
                                   int screenWidth, int screenHeight, int centerX, int baseY, int gap, int idx) {
        List<String> autoIds = new ArrayList<>();
        List<Integer> autoWidths = new ArrayList<>();

        for (String id : UserConfig.ICON_ROW_IDS) {
            MenuConfig.DefaultButton cfg = btnMap.get(id);
            if ((cfg != null && cfg.hide) || UserConfig.getInstance().isButtonHidden(id)) continue;

            int w = (cfg != null && cfg.width != -1) ? cfg.width : mc.font.width(Component.translatable(vanillaKey(id))) + 16;
            if (UserConfig.getInstance().hasButtonPosition(id) || (cfg != null && cfg.x != -1 && cfg.y != -1)) {
                int fx = (cfg != null && cfg.x != -1) ? percentToPixels(cfg.x, screenWidth) : centerX - w / 2;
                int fy = (cfg != null && cfg.y != -1) ? percentToPixels(cfg.y, screenHeight) : baseY + gap * idx;
                addBuiltButton(config, screen, mc, id, cfg, fx, fy, w);
                continue;
            }
            autoIds.add(id);
            autoWidths.add(w);
        }
        if (autoIds.isEmpty()) return idx;

        int spacing = 4;
        int totalWidth = autoWidths.stream().mapToInt(Integer::intValue).sum() + spacing * (autoIds.size() - 1);
        int x = centerX - totalWidth / 2;
        int y = baseY + gap * idx;
        for (int i = 0; i < autoIds.size(); i++) {
            String id = autoIds.get(i);
            int w = autoWidths.get(i);
            addBuiltButton(config, screen, mc, id, btnMap.get(id), x, y, w);
            x += w + spacing;
        }
        return idx + 1;
    }

    @Unique
    private void addBuiltButton(MenuConfig config, TitleScreen screen, Minecraft mc, String id, MenuConfig.DefaultButton cfg,
                                 int x, int y, int width) {
        UserConfig user = UserConfig.getInstance();
        UserConfig.ButtonOverride override = user.buttonOverride(id);
        boolean userPositioned = override != null && override.x >= 0 && override.y >= 0;

        width = Math.max(width, MIN_BUTTON_WIDTH);
        int defaultX = clampOnScreen(x, width, screen.width);
        int defaultY = clampOnScreen(y, 20, screen.height);
        x = defaultX;
        y = defaultY;
        if (userPositioned) {
            // user.json override wins over the menu.json default / automatic layout.
            x = clampOnScreen(percentToPixels(override.x, screen.width), width, screen.width);
            y = clampOnScreen(percentToPixels(override.y, screen.height), 20, screen.height);
        }

        Component text = Component.translatable(vanillaKey(id));
        String image = resolveButtonImage(cfg != null ? cfg.image : null, config);
        boolean hideText = cfg != null && cfg.hideText;
        Button.Builder builder = Button.builder(text, btn -> runDefaultAction(mc, screen, id)).bounds(x, y, width, 20);
        Button button = (image != null) ? builder.build(b -> new ImageButton(b, image, hideText)) : builder.build();
        ((ScreenInvoker)(Object)screen).invokeAddRenderableWidget(button);

        builtWidgetIds.put(button, id);
        ButtonLayout.record(new ButtonLayout.Built(id, button.getX(), button.getY(), button.getWidth(), button.getHeight(),
            defaultX, defaultY, userPositioned));
    }

    /** Vanilla translation key for each recognized default button id (see TitleScreen/CommonButtons/ModsButton). */
    @Unique
    private static String vanillaKey(String id) {
        return UserConfig.vanillaKey(id);
    }

    /** Replicates the vanilla action for each recognized default button id (see TitleScreen.init()). */
    @Unique
    private void runDefaultAction(Minecraft mc, TitleScreen screen, String id) {
        switch (id) {
            case "singleplayer" -> mc.setScreenAndShow(new SelectWorldScreen(screen));
            case "multiplayer" -> mc.setScreenAndShow(mc.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(screen) : new SafetyScreen(screen));
            case "realms" -> mc.setScreenAndShow(new RealmsMainScreen(screen));
            case "options" -> mc.setScreenAndShow(new OptionsScreen(screen, mc.options, false));
            case "quit" -> mc.stop();
            case "friends" -> OnlineOptionsScreen.confirmFriendsListEnabled(mc, () -> mc.setScreenAndShow(new FriendsOverlayScreen(screen)), screen);
            case "language" -> mc.setScreenAndShow(new LanguageSelectScreen(screen, mc.options, mc.getLanguageManager()));
            case "accessibility" -> mc.setScreenAndShow(new AccessibilityOptionsScreen(screen, mc.options));
            case "mods" -> mc.setScreenAndShow(ModListScreen.create(screen));
        }
    }

    @Unique
    private String resolveButtonImage(String ownImage, MenuConfig config) {
        // The theme draws buttons from its palette/sprites; legacy per-button images only apply in custom/none mode.
        if (ThemeManager.isScreenThemed((TitleScreen)(Object)this)) return null;
        if (ownImage != null && !ownImage.isEmpty()) return ownImage;
        String fallback = config.buttons.globalImage;
        return (fallback != null && !fallback.isEmpty()) ? fallback : null;
    }

    /** Theme-driven title screen: theme background/logos plus the menu.json layout (buttons, title, overlays). */
    @Unique
    private void renderThemeScreen(GuiGraphicsExtractor extractor, ThemeConfig theme, MenuConfig config,
                                   int mouseX, int mouseY, float partialTick) {
        TitleScreen screen = (TitleScreen)(Object)this;
        ThemeRenderer.renderBackground(extractor, screen.width, screen.height, theme);
        ThemeRenderer.renderLogos(extractor, screen, theme.logos);
        renderCustomTitle(extractor, config);
        renderTitleWidgets(extractor, mouseX, mouseY, partialTick);
        renderImageOverlays(extractor, config);
    }

    @Unique
    private void addCustomButtons(MenuConfig config, int screenWidth, int screenHeight) {
        for (MenuConfig.CustomButton cb : config.buttons.custom) {
            if (cb.x == -999 || cb.y == -999) continue; // no position defined -> hidden

            int w = Math.max(cb.width, MIN_BUTTON_WIDTH);
            int bx = clampOnScreen(percentToPixels(cb.x, screenWidth), w, screenWidth);
            int by = clampOnScreen(percentToPixels(cb.y, screenHeight), cb.height, screenHeight);

            String image = resolveButtonImage(cb.image, config);
            Button.Builder builder = Button.builder(Component.literal(cb.text), btn -> handleCustomAction(cb))
                .bounds(bx, by, w, cb.height);
            Button button = (image != null) ? builder.build(b -> new ImageButton(b, image, cb.hideText)) : builder.build();
            ((ScreenInvoker)(Object)this).invokeAddRenderableWidget(button);
        }
    }

    /** A vanilla {@link Button} that renders a custom image instead of the vanilla sprite behind its label. */
    private static class ImageButton extends Button {
        private final String imageRef;
        private final boolean hideText;

        protected ImageButton(Builder builder, String imageRef, boolean hideText) {
            super(builder);
            this.imageRef = imageRef;
            this.hideText = hideText;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Identifier tex = TextureResolver.resolve(imageRef);
            if (tex != null) {
                graphics.blit(tex, getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0.0F, 1.0F, 0.0F, 1.0F);
            } else {
                extractDefaultSprite(graphics);
            }
            // The image itself doesn't react to mouse state like the vanilla sprite does, so overlay a
            // faint highlight on hover/focus and darken when inactive, matching vanilla button feedback.
            if (!isActive()) {
                graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0x80000000);
            } else if (isHoveredOrFocused()) {
                graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0x40FFFFFF);
            }
            if (!hideText) {
                extractDefaultLabel(graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE));
            }
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void onExtractRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!Config.ENABLE_MOD.getAsBoolean()) return;

        MenuConfig config = MenuConfig.getInstance();
        ThemeConfig theme = ThemeManager.activeThemeForScreen((TitleScreen)(Object)this);
        if (theme != null) {
            try {
                renderThemeScreen(extractor, theme, config, mouseX, mouseY, partialTick);
                ci.cancel();
                return;
            } catch (Exception e) {
                ThemeManager.logRenderError("TitleScreenMixin", e);
            }
        }

        String titleType = config.title != null ? config.title.type : "vanilla";
        String bgType = config.background.type;

        if ("vanilla".equals(titleType) && "panorama".equals(bgType)) return;
        if ("vanilla".equals(titleType) && "custom_panorama".equals(bgType)) return;
        if (!"vanilla".equals(titleType) && ("panorama".equals(bgType) || "custom_panorama".equals(bgType))) {
            renderCustomTitle(extractor, config);
            renderLogos(extractor, config);
            return;
        }

        renderCustomBackground(extractor, config);
        renderCustomTitle(extractor, config);
        renderLogos(extractor, config);
        renderTitleWidgets(extractor, mouseX, mouseY, partialTick);
        renderImageOverlays(extractor, config);
        ci.cancel();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void onTick(CallbackInfo ci) {
        if (!Config.ENABLE_MOD.getAsBoolean()) return;
        MenuConfig config = MenuConfig.getInstance();
        if (!"slide_right".equals(config.buttonAnimation.type)) return;
        if (animationStartTime == 0 || animatedWidgets.isEmpty()) return;

        long elapsed = System.currentTimeMillis() - animationStartTime;
        float progress = Math.min(1.0f, (float)elapsed / config.buttonAnimation.duration);
        float eased = 1.0f - (1.0f - progress) * (1.0f - progress);

        for (Map.Entry<AbstractWidget, MenuConfig.Position> e : animatedWidgets.entrySet()) {
            int x = (int)(e.getValue().x - config.buttonAnimation.offset * (1.0f - eased));
            e.getKey().setX(Math.max(0, x));
        }

        if (progress >= 1.0f) {
            for (Map.Entry<AbstractWidget, MenuConfig.Position> e : animatedWidgets.entrySet())
                e.getKey().setX(e.getValue().x);
            animatedWidgets.clear();
            animationStartTime = 0;
        }
    }

    @Unique
    private void renderCustomTitle(GuiGraphicsExtractor extractor, MenuConfig config) {
        if (config.title == null || "hidden".equals(config.title.type)) return;
        TitleScreen screen = (TitleScreen)(Object)this;

        if ("image".equals(config.title.type)) {
            try {
                Identifier loc = Identifier.parse(config.title.image);
                float s = config.title.scale;
                if (config.title.animated) {
                    float phase = (float)(System.currentTimeMillis() / 1000.0 * config.title.animSpeed);
                    s *= 1.0f + (float)Math.sin(phase) * config.title.animRange;
                }
                int tw = 310;
                int th = 44;
                int tx = percentToPixels(config.title.x, screen.width);
                int ty = percentToPixels(config.title.y, screen.height);
                int sw = (int)(tw * s);
                int sh = (int)(th * s);
                int cx = tx + sw / 2;
                int cy = ty + sh / 2;
                extractor.blit(loc, tx, ty, tx + sw, ty + sh, 0.0F, 1.0F, 0.0F, 1.0F);
            } catch (Exception ignored) {}
        }
    }

    @Unique
    private void renderLogos(GuiGraphicsExtractor extractor, MenuConfig config) {
        if (config.logos == null) return;
        TitleScreen screen = (TitleScreen)(Object)this;
        renderLogo(extractor, screen, config.logos.topLeft, true);
        renderLogo(extractor, screen, config.logos.topRight, false);
    }

    @Unique
    private void renderLogo(GuiGraphicsExtractor extractor, TitleScreen screen, MenuConfig.LogoConfig logo, boolean anchorLeft) {
        if (logo == null || !logo.enabled || logo.image == null || logo.image.isEmpty()) return;
        Identifier tex = TextureResolver.resolve(logo.image);
        if (tex == null) return;

        int h = logo.height > 0 ? logo.height : 48;
        int w = logo.width;
        if (w <= 0) {
            int[] dims = TextureResolver.dimensions(logo.image);
            w = (dims != null && dims[1] > 0) ? Math.round(h * (dims[0] / (float) dims[1])) : h;
        }
        int y = (logo.y == -1) ? 10 : percentToPixels(logo.y, screen.height);
        int x;
        if (logo.x == -1) x = anchorLeft ? 10 : screen.width - w - 10;
        else x = percentToPixels(logo.x, screen.width);

        extractor.blit(tex, x, y, x + w, y + h, 0.0F, 1.0F, 0.0F, 1.0F);
    }

    @Unique
    private void loadCustomPanoramaTextures(MenuConfig config) {
        if (!"custom_panorama".equals(config.background.type)) return;
        List<String> files = config.background.panorama.files;
        if (files == null || files.size() < 6) return;
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < 6; i++) {
            String path = files.get(i);
            if (path == null || path.isEmpty()) continue;
            int idx = i;
            try {
                NativeImage image = TextureResolver.loadNativeImage(path);
                if (image != null)
                    mc.getTextureManager().register(PANORAMA_PATHS[idx], new DynamicTexture(() -> "skd_pano_" + idx, image));
            } catch (Exception ignored) {}
        }
    }

    @Unique
    private void setupButtonAnimation(MenuConfig config, List<AbstractWidget> widgets) {
        String t = config.buttonAnimation.type;
        if (t == null || "none".equals(t)) return;
        animationStartTime = System.currentTimeMillis();
        animatedWidgets.clear();
        for (AbstractWidget w : widgets) {
            if (!w.visible) continue;
            if (ForeignWidgets.isForeign(w)) continue;
            animatedWidgets.put(w, new MenuConfig.Position(w.getX(), w.getY()));
            // Never push a widget to a negative X: on this MC version, GuiRenderer's scissor rejects
            // any out-of-bounds rectangle, which crashes the game for widgets whose label needs to
            // auto-scroll (narrow buttons with long text) while positioned off the left edge.
            if ("slide_right".equals(t)) w.setX(Math.max(0, w.getX() - config.buttonAnimation.offset));
        }
    }

    @Unique
    private void renderCustomBackground(GuiGraphicsExtractor extractor, MenuConfig config) {
        TitleScreen s = (TitleScreen)(Object)this;
        switch (config.background.type) {
            case "image" -> renderFixedImageBackground(extractor, s, config.background.image);
            case "color" -> extractor.fill(0, 0, s.width, s.height, config.background.color.color);
            case "animated" -> renderAnimatedBackground(extractor, s, config);
        }
    }

    /** Renders a single fixed background image, preserving aspect ratio ("cover" fit) and applying the configured zoom effect. */
    @Unique
    private void renderFixedImageBackground(GuiGraphicsExtractor e, TitleScreen s, MenuConfig.ImageConfig imgCfg) {
        String p = imgCfg.path;
        if (p == null || p.isEmpty()) { renderFallback(e, s); return; }
        Identifier tex = TextureResolver.resolve(p);
        if (tex == null) { renderFallback(e, s); return; }

        float u0 = 0f, u1 = 1f, v0 = 0f, v1 = 1f;
        if (!"stretch".equals(imgCfg.fit)) {
            int[] dims = TextureResolver.dimensions(p);
            if (dims != null && dims[0] > 0 && dims[1] > 0) {
                float imgAspect = dims[0] / (float) dims[1];
                float screenAspect = s.width / (float) Math.max(1, s.height);

                float visW, visH;
                if (imgAspect > screenAspect) { visW = screenAspect / imgAspect; visH = 1f; }
                else { visW = 1f; visH = imgAspect / screenAspect; }

                float scale = computeZoomScale(imgCfg.effect);
                visW = Math.min(1f, visW / scale);
                visH = Math.min(1f, visH / scale);

                u0 = (1f - visW) / 2f; u1 = 1f - u0;
                v0 = (1f - visH) / 2f; v1 = 1f - v0;
            }
        }
        e.blit(tex, 0, 0, s.width, s.height, u0, u1, v0, v1);
    }

    /** Smooth breathing zoom oscillating between minScale and maxScale over durationMs, no jump cuts. */
    @Unique
    private float computeZoomScale(MenuConfig.EffectConfig effect) {
        if (effect == null || !"zoom".equals(effect.type) || effect.durationMs <= 0) return 1f;
        double t = (System.currentTimeMillis() % effect.durationMs) / (double) effect.durationMs;
        double wave = 0.5 - 0.5 * Math.cos(t * Math.PI * 2);
        return (float) (effect.minScale + (effect.maxScale - effect.minScale) * wave);
    }

    @Unique
    private void renderImageBackground(GuiGraphicsExtractor e, TitleScreen s, String p) {
        if (p == null || p.isEmpty()) { renderFallback(e, s); return; }
        Identifier tex = TextureResolver.resolve(p);
        if (tex == null) { renderFallback(e, s); return; }
        e.blit(tex, 0, 0, s.width, s.height, 0.0F, 1.0F, 0.0F, 1.0F);
    }

    @Unique
    private void renderAnimatedBackground(GuiGraphicsExtractor e, TitleScreen s, MenuConfig c) {
        List<String> fr = c.background.animation.frames;
        if (fr == null || fr.isEmpty()) { renderFallback(e, s); return; }
        int fi = (int)((System.currentTimeMillis() / c.background.animation.frameTimeMs) % fr.size());
        if (!c.background.animation.loop && fi >= fr.size()) fi = fr.size() - 1;
        renderImageBackground(e, s, fr.get(Math.min(fi, Math.max(0, fr.size() - 1))));
    }

    @Unique
    private void renderFallback(GuiGraphicsExtractor e, TitleScreen s) {
        e.fill(0, 0, s.width, s.height, 0xFF000000);
    }

    @Unique
    private void renderTitleWidgets(GuiGraphicsExtractor e, int mx, int my, float pt) {
        for (Renderable r : ((TitleScreen)(Object)this).renderables)
            r.extractRenderState(e, mx, my, pt);
    }

    @Unique
    private void renderImageOverlays(GuiGraphicsExtractor e, MenuConfig c) {
        for (MenuConfig.ImageOverlay o : c.images) {
            if (o.path == null || o.path.isEmpty()) continue;
            Identifier loc;
            try { loc = Identifier.parse(o.path); } catch (Exception ex) { continue; }
            int w = o.width > 0 ? o.width : 64;
            int h = o.height > 0 ? o.height : 64;
            TitleScreen screen = (TitleScreen)(Object)this;
            int x = (o.x == -1) ? screen.width - w - 10 : percentToPixels(o.x, screen.width);
            int y = (o.y == -1) ? 10 : percentToPixels(o.y, screen.height);
            e.blit(loc, x, y, x + w, y + h, 0.0F, 1.0F, 0.0F, 1.0F);
        }
    }

    @Unique
    private void handleCustomAction(MenuConfig.CustomButton btn) {
        if (btn.action == null || btn.action.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        TitleScreen screen = (TitleScreen)(Object)this;
        switch (btn.action) {
            case "command" -> {
                if (mc.player != null && btn.command != null && !btn.command.isEmpty())
                    mc.player.connection.sendCommand(btn.command);
            }
            case "open_singleplayer" -> mc.setScreenAndShow(new SelectWorldScreen(screen));
            case "open_multiplayer" -> mc.setScreenAndShow(new JoinMultiplayerScreen(screen));
            case "open_options" -> mc.setScreenAndShow(new OptionsScreen(screen, mc.options, false));
            case "quit" -> mc.stop();
            case "open_url" -> {
                if (btn.command != null && !btn.command.isEmpty()) {
                    try { java.awt.Desktop.getDesktop().browse(new java.net.URI(btn.command)); }
                    catch (Exception ignored) {}
                }
            }
        }
    }
}
