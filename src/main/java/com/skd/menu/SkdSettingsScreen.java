package com.skd.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * In-game editor for {@code config/skd_menu/user.json}: theme selection, background URL,
 * skin scope, background zoom and per-button visibility/layout. Reachable only from the
 * title screen's top-right logo.
 */
public class SkdSettingsScreen extends Screen {
    private static final int MIN_BUTTON_WIDTH = 20;
    private static final int GAP = 8;
    /** Toggle columns in the Buttons section; extra ids paginate when they do not fit in 4 rows of 2. */
    private static final int TOGGLE_COLUMNS = 2;
    private static final int MAX_TOGGLE_ROWS = 4;

    /** Extra vertical space reserved for the separator line above the Done / Cancel row. */
    private static final int SEPARATOR_SPACE = 6;

    private final Screen parent;
    private final String originalTheme;
    private final String originalUrl;
    private final boolean originalSkinAllScreens;
    private final boolean originalBackgroundZoom;
    private final boolean originalMenuMusic;
    private final float originalPauseAlpha;
    private Map<String, UserConfig.ButtonOverride> originalButtons;

    private List<String> themeIds;
    private int themeIndex;
    private Component statusOverride;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int contentX;
    private int contentWidth;
    private int themeY;
    private int urlLabelY;
    private int urlBoxY;
    private int applyY;
    private int statusY;
    private int skinY;
    private int zoomY;
    private int pauseY;
    private int buttonsHeaderY;
    private int togglesAreaY;
    private int navY;
    private int editY;
    private int doneY;

    private boolean hasButtonsNav;
    private int toggleRows;
    private int buttonPages = 1;
    private int buttonsPage;
    private List<String> toggleIds;
    private final List<Button> toggleButtons = new ArrayList<>();

    private EditBox urlBox;
    private Button themeButton;
    private Button skinButton;
    private Button zoomButton;
    private Button musicButton;
    private PauseOpacitySlider pauseSlider;

    public SkdSettingsScreen(Screen parent) {
        super(Component.translatable("skd_menu.settings.title"));
        this.parent = parent;
        UserConfig user = UserConfig.getInstance();
        this.originalTheme = user.theme;
        this.originalUrl = user.backgroundUrl;
        this.originalSkinAllScreens = user.skinAllScreens;
        this.originalBackgroundZoom = user.backgroundZoom;
        this.originalMenuMusic = user.menuMusic;
        this.originalPauseAlpha = user.pauseAlpha;
        this.originalButtons = UserConfig.copyButtonMap(user.buttons);
    }

    @Override
    protected void init() {
        themeIds = ThemeManager.availableThemeIds();
        themeIndex = themeIds.indexOf(currentThemeId());
        layout();

        themeButton = Button.builder(themeLabel(), button -> cycleTheme())
            .bounds(contentX, themeY, contentWidth, rowHeight()).build();
        addRenderableWidget(themeButton);

        UserConfig user = UserConfig.getInstance();
        urlBox = new EditBox(font, contentX, urlBoxY, contentWidth, rowHeight(),
            Component.translatable("skd_menu.settings.background_url"));
        urlBox.setMaxLength(2048);
        urlBox.setValue(user.backgroundUrl == null ? "" : user.backgroundUrl);
        urlBox.setHint(Component.translatable("skd_menu.settings.url.hint"));
        urlBox.setResponder(value -> statusOverride = null);
        addRenderableWidget(urlBox);

        int halfWidth = Math.max(MIN_BUTTON_WIDTH, (contentWidth - GAP) / 2);
        int secondWidth = Math.max(MIN_BUTTON_WIDTH, contentWidth - halfWidth - GAP);
        addRenderableWidget(Button.builder(Component.translatable("skd_menu.settings.apply"), button -> applyUrl())
            .bounds(contentX, applyY, halfWidth, rowHeight()).build());
        addRenderableWidget(Button.builder(Component.translatable("skd_menu.settings.reset"), button -> resetUrl())
            .bounds(contentX + halfWidth + GAP, applyY, secondWidth, rowHeight()).build());

        skinButton = Button.builder(toggleLabel("skd_menu.settings.skin_all_screens", user.skinAllScreens), button -> {
            UserConfig config = UserConfig.getInstance();
            config.skinAllScreens = !config.skinAllScreens;
            skinButton.setMessage(toggleLabel("skd_menu.settings.skin_all_screens", config.skinAllScreens));
        }).bounds(contentX, skinY, contentWidth, rowHeight()).build();
        addRenderableWidget(skinButton);

        zoomButton = Button.builder(toggleLabel("skd_menu.settings.background_zoom", user.backgroundZoom), button -> {
            UserConfig config = UserConfig.getInstance();
            config.backgroundZoom = !config.backgroundZoom;
            zoomButton.setMessage(toggleLabel("skd_menu.settings.background_zoom", config.backgroundZoom));
        }).bounds(contentX, zoomY, Math.max(MIN_BUTTON_WIDTH, (contentWidth - GAP) / 2), rowHeight()).build();
        addRenderableWidget(zoomButton);

        int zoomWidth = Math.max(MIN_BUTTON_WIDTH, (contentWidth - GAP) / 2);
        musicButton = Button.builder(toggleLabel("skd_menu.settings.menu_music", user.menuMusic), button -> {
            UserConfig config = UserConfig.getInstance();
            config.menuMusic = !config.menuMusic;
            musicButton.setMessage(toggleLabel("skd_menu.settings.menu_music", config.menuMusic));
        }).bounds(contentX + zoomWidth + GAP, zoomY, Math.max(MIN_BUTTON_WIDTH, contentWidth - zoomWidth - GAP), rowHeight()).build();
        addRenderableWidget(musicButton);

        pauseSlider = new PauseOpacitySlider(contentX, pauseY, contentWidth, rowHeight(), effectivePauseOpacity());
        addRenderableWidget(pauseSlider);

        initButtonsSection();

        int doneWidth = Math.max(MIN_BUTTON_WIDTH, (contentWidth - GAP) / 2);
        int cancelWidth = Math.max(MIN_BUTTON_WIDTH, contentWidth - doneWidth - GAP);
        addRenderableWidget(Button.builder(Component.translatable("skd_menu.settings.done"), button -> done())
            .bounds(contentX, doneY, doneWidth, rowHeight()).build());
        addRenderableWidget(Button.builder(Component.translatable("skd_menu.settings.cancel"), button -> cancel())
            .bounds(contentX + doneWidth + GAP, doneY, cancelWidth, rowHeight()).build());

        addCodexIcon();

        if (urlBox != null) setInitialFocus(urlBox);
    }

    /**
     * Codex website icon in the top-left corner of the panel. The attention arrow sits outside the panel
     * (pointing at the icon) when there is room on its left, otherwise inside, to the right of the icon.
     */
    private void addCodexIcon() {
        ThemeConfig theme = ThemeManager.activeThemeForScreen(this);
        if (theme == null) return;
        int size = 16;
        int x = panelX + 6;
        int y = panelY + 5;
        boolean arrowOutside = panelX >= CodexIconButton.ARROW_WIDTH + 12;
        addRenderableWidget(new CodexIconButton(x, y, size, theme, this, arrowOutside));
    }

    /** Creates the per-button toggles, the page navigation and the edit/reset row. */
    private void initButtonsSection() {
        toggleIds = new ArrayList<>(UserConfig.knownButtonIds());
        for (UserConfig.ForeignButton foreign : UserConfig.foreignButtons()) toggleIds.add(foreign.id);
        toggleButtons.clear();
        int colWidth = Math.max(MIN_BUTTON_WIDTH, (contentWidth - GAP) / 2);
        for (String id : toggleIds) {
            Button toggle = Button.builder(buttonToggleLabel(id), button -> {
                UserConfig config = UserConfig.getInstance();
                config.setButtonHidden(id, !config.isButtonHidden(id));
                button.setMessage(buttonToggleLabel(id));
            }).bounds(0, 0, colWidth, rowHeight()).build();
            toggleButtons.add(toggle);
            addRenderableWidget(toggle);
        }
        placeToggles();

        if (hasButtonsNav) {
            int navWidth = Math.max(MIN_BUTTON_WIDTH, 40);
            addRenderableWidget(Button.builder(Component.literal("<"), button -> flipButtonsPage(-1))
                .bounds(contentX, navY, navWidth, rowHeight()).build());
            addRenderableWidget(Button.builder(Component.literal(">"), button -> flipButtonsPage(1))
                .bounds(contentX + contentWidth - navWidth, navY, navWidth, rowHeight()).build());
        }

        int halfWidth = Math.max(MIN_BUTTON_WIDTH, (contentWidth - GAP) / 2);
        int secondWidth = Math.max(MIN_BUTTON_WIDTH, contentWidth - halfWidth - GAP);
        addRenderableWidget(Button.builder(Component.translatable("skd_menu.settings.edit_buttons"), button -> openButtonEditor())
            .bounds(contentX, editY, halfWidth, rowHeight()).build());
        addRenderableWidget(Button.builder(Component.translatable("skd_menu.settings.reset_layout"), button -> resetButtonLayout())
            .bounds(contentX + halfWidth + GAP, editY, secondWidth, rowHeight()).build());
    }

    private int togglesPerPage() {
        return Math.max(1, toggleRows * TOGGLE_COLUMNS);
    }

    /** Repositions the toggle widgets for the current page; only the visible page's widgets are shown. */
    private void placeToggles() {
        int colWidth = Math.max(MIN_BUTTON_WIDTH, (contentWidth - GAP) / 2);
        int perPage = togglesPerPage();
        for (int i = 0; i < toggleButtons.size(); i++) {
            Button toggle = toggleButtons.get(i);
            int inPage = i - buttonsPage * perPage;
            if (inPage < 0 || inPage >= perPage) {
                toggle.visible = false;
                continue;
            }
            int row = inPage / TOGGLE_COLUMNS;
            int col = inPage % TOGGLE_COLUMNS;
            toggle.visible = true;
            toggle.setWidth(colWidth);
            toggle.setHeight(rowHeight());
            toggle.setX(contentX + col * (colWidth + GAP));
            toggle.setY(togglesAreaY + row * (rowHeight() + smallGap()));
        }
    }

    private void flipButtonsPage(int delta) {
        int page = Math.max(0, Math.min(buttonPages - 1, buttonsPage + delta));
        if (page == buttonsPage) return;
        buttonsPage = page;
        placeToggles();
    }

    private void openButtonEditor() {
        Minecraft.getInstance().setScreenAndShow(new ButtonEditScreen(this));
    }

    private void resetButtonLayout() {
        UserConfig.getInstance().clearButtonOverrides();
        for (int i = 0; i < toggleButtons.size(); i++) {
            toggleButtons.get(i).setMessage(buttonToggleLabel(toggleIds.get(i)));
        }
    }

    private Component buttonToggleLabel(String id) {
        UserConfig user = UserConfig.getInstance();
        Component state = Component.translatable(user.isButtonHidden(id)
            ? "skd_menu.settings.value.off" : "skd_menu.settings.value.on");
        String foreignLabel = UserConfig.foreignButtonLabel(id);
        Component name = foreignLabel != null
            ? Component.literal(foreignLabel)
            : Component.translatable(UserConfig.vanillaKey(id));
        return Component.translatable("skd_menu.settings.button_toggle", name, state);
    }

    private void layout() {
        int lineHeight = Math.max(9, font.lineHeight);
        int rowHeight = rowHeight();
        int gap = gap();
        int smallGap = smallGap();

        int availableWidth = Math.max(40, width - 16);
        panelWidth = Math.min(380, availableWidth);
        contentWidth = Math.max(MIN_BUTTON_WIDTH, panelWidth - 32);
        panelX = Math.max(0, (width - panelWidth) / 2);

        // Fixed content above the toggle grid (title, theme, url, apply/reset, status, skin, zoom, header).
        int topBlock = 8 + lineHeight + 6 + rowHeight + gap + lineHeight + 2 + rowHeight + gap
            + rowHeight + smallGap + lineHeight + gap + rowHeight + smallGap + rowHeight + smallGap
            + rowHeight + smallGap + lineHeight + smallGap;
        // Fixed content below the toggle grid (edit row, done row, bottom padding).
        // Gap before the edit row + edit row + gap + done row + padding so the buttons never touch the panel border.
        int bottomBlock = gap + rowHeight + gap + SEPARATOR_SPACE + rowHeight + 10;
        // Page navigation row, budgeted pessimistically; freed again when a single page is enough.
        int navBlock = rowHeight + smallGap;

        int toggleCount = UserConfig.knownButtonIds().size() + UserConfig.foreignButtons().size();
        int available = Math.max(0, (height - 8) - topBlock - bottomBlock - navBlock);
        toggleRows = Math.max(1, Math.min(MAX_TOGGLE_ROWS, (available + smallGap) / (rowHeight + smallGap)));
        hasButtonsNav = toggleRows < MAX_TOGGLE_ROWS || toggleCount > toggleRows * TOGGLE_COLUMNS;
        int perPage = Math.max(1, toggleRows * TOGGLE_COLUMNS);
        buttonPages = Math.max(1, (toggleCount + perPage - 1) / perPage);
        if (!hasButtonsNav) navBlock = 0;

        int requiredHeight = topBlock + toggleRows * (rowHeight + smallGap) - smallGap
            + navBlock + bottomBlock;
        panelHeight = Math.min(Math.max(20, height - 8), requiredHeight);
        panelY = Math.max(4, (height - panelHeight) / 2);
        contentX = panelX + 16;

        int top = panelY + 8;
        themeY = top + lineHeight + 6;
        urlLabelY = themeY + rowHeight + gap;
        urlBoxY = urlLabelY + lineHeight + 2;
        applyY = urlBoxY + rowHeight + gap;
        statusY = applyY + rowHeight + smallGap;
        skinY = statusY + lineHeight + gap;
        zoomY = skinY + rowHeight + smallGap;
        pauseY = zoomY + rowHeight + smallGap;
        buttonsHeaderY = pauseY + rowHeight + smallGap;
        togglesAreaY = buttonsHeaderY + lineHeight + smallGap;
        int togglesHeight = toggleRows * (rowHeight + smallGap) - smallGap;
        if (hasButtonsNav) {
            navY = togglesAreaY + togglesHeight + smallGap;
            editY = navY + rowHeight + gap;
        } else {
            navY = togglesAreaY + togglesHeight;
            editY = navY + gap;
        }
        doneY = editY + rowHeight + gap + SEPARATOR_SPACE;
        buttonsPage = Math.max(0, Math.min(buttonPages - 1, buttonsPage));
    }

    private int rowHeight() {
        return height < 220 ? 18 : 20;
    }

    private int gap() {
        return height < 220 ? 6 : 8;
    }

    private int smallGap() {
        return height < 220 ? 4 : 6;
    }

    private String currentThemeId() {
        String override = UserConfig.getInstance().overrideTheme();
        if (override != null) return override.trim().toLowerCase(Locale.ROOT);
        String fromMenu = MenuConfig.getInstance().theme;
        return fromMenu == null ? "" : fromMenu.trim().toLowerCase(Locale.ROOT);
    }

    private Component themeLabel() {
        String id = currentThemeId();
        if (id.isEmpty() || id.equals("custom") || id.equals("none")) {
            return Component.translatable("skd_menu.settings.theme",
                Component.translatable("skd_menu.settings.theme.legacy"));
        }
        return Component.translatable("skd_menu.settings.theme", ThemeManager.displayName(id));
    }

    private Component toggleLabel(String key, boolean value) {
        Component state = Component.translatable(value ? "skd_menu.settings.value.on" : "skd_menu.settings.value.off");
        return Component.translatable(key, state);
    }

    /** The effective pause-menu opacity: the user value when set, otherwise the active theme's default. */
    private float effectivePauseOpacity() {
        UserConfig user = UserConfig.getInstance();
        float value = user.pauseAlpha >= 0f ? user.pauseAlpha : themePauseAlpha();
        return Math.max(0f, Math.min(1f, value));
    }

    private float themePauseAlpha() {
        ThemeConfig theme = ThemeManager.activeThemeForScreen(this);
        return theme != null && theme.background != null ? theme.background.pauseAlpha : 0.25f;
    }

    /** Themed slider (rendered by {@code AbstractSliderButtonMixin}) for the pause-menu background opacity, in 5% steps. */
    private class PauseOpacitySlider extends AbstractSliderButton {
        private PauseOpacitySlider(int x, int y, int w, int h, double initialValue) {
            super(x, y, w, h, Component.empty(), initialValue);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(pauseOpacityLabel());
        }

        @Override
        protected void applyValue() {
            UserConfig config = UserConfig.getInstance();
            config.pauseAlpha = Math.round(value * 20f) / 20f;
        }

        private Component pauseOpacityLabel() {
            int percent = Math.round((float) Math.round(value * 20f) / 20f * 100f);
            return Component.translatable("skd_menu.settings.pause_opacity", percent);
        }
    }

    private void cycleTheme() {
        if (themeIds == null || themeIds.isEmpty()) return;
        themeIndex = (themeIndex + 1) % themeIds.size();
        UserConfig.getInstance().theme = themeIds.get(themeIndex);
        ThemeManager.invalidate();
        themeButton.setMessage(themeLabel());
    }

    private void applyUrl() {
        if (urlBox == null) return;
        String value = urlBox.getValue() == null ? "" : urlBox.getValue().trim();
        UserConfig user = UserConfig.getInstance();
        statusOverride = null;

        if (value.isEmpty()) {
            String previous = user.backgroundUrl;
            user.backgroundUrl = "";
            TextureResolver.invalidate(previous);
            return;
        }
        if (!TextureResolver.isValidHttpUrl(value)) {
            statusOverride = Component.translatable("skd_menu.settings.status.failed");
            return;
        }

        String previous = user.backgroundUrl;
        if (!value.equals(previous)) {
            user.backgroundUrl = value;
            TextureResolver.invalidate(previous);
            TextureResolver.invalidate(value);
        } else if (TextureResolver.hasFailed(value)) {
            // Allow an explicit Apply to retry a URL that failed earlier.
            TextureResolver.invalidate(value);
        }
        TextureResolver.resolve(value);
    }

    private void resetUrl() {
        UserConfig user = UserConfig.getInstance();
        TextureResolver.invalidate(user.backgroundUrl);
        user.backgroundUrl = "";
        statusOverride = null;
        if (urlBox != null) urlBox.setValue("");
    }

    private void done() {
        applyUrl();
        UserConfig.save();
        ThemeManager.invalidate();
        String url = UserConfig.getInstance().effectiveBackgroundUrl();
        if (!url.isEmpty()) TextureResolver.resolve(url);
        close();
    }

    /** Called by the button editor after it saved: the new positions become the baseline Cancel restores. */
    void commitButtons() {
        originalButtons = UserConfig.copyButtonMap(UserConfig.getInstance().buttons);
    }

    private void cancel() {
        UserConfig user = UserConfig.getInstance();
        String current = user.backgroundUrl;
        user.theme = originalTheme;
        user.backgroundUrl = originalUrl;
        user.skinAllScreens = originalSkinAllScreens;
        user.backgroundZoom = originalBackgroundZoom;
        user.menuMusic = originalMenuMusic;
        user.pauseAlpha = originalPauseAlpha;
        user.buttons = UserConfig.copyButtonMap(originalButtons);
        if (!Objects.equals(current, originalUrl)) {
            TextureResolver.invalidate(current);
            TextureResolver.invalidate(originalUrl);
        }
        ThemeManager.invalidate();
        close();
    }

    private void close() {
        Minecraft.getInstance().setScreenAndShow(parent != null ? parent : new TitleScreen());
    }

    @Override
    public void onClose() {
        cancel();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        ThemeConfig theme = ThemeManager.activeThemeForScreen(this);
        if (theme == null) {
            super.extractBackground(graphics, mouseX, mouseY, partialTick);
            return;
        }
        try {
            ThemeRenderer.renderBackground(graphics, width, height, theme);
            ThemeRenderer.drawPanel(graphics, theme, panelX, panelY, panelWidth, panelHeight);
            graphics.centeredText(font, title, width / 2, panelY + 8, theme.palette.accentBright());
            graphics.text(font, Component.translatable("skd_menu.settings.background_url"),
                contentX, urlLabelY, theme.palette.textDim());
            graphics.text(font, statusText(), contentX, statusY, statusColor(theme));
            graphics.text(font, Component.translatable("skd_menu.settings.buttons"),
                contentX, buttonsHeaderY, theme.palette.textDim());
            if (hasButtonsNav) {
                Component page = Component.translatable("skd_menu.settings.page", buttonsPage + 1, buttonPages);
                graphics.centeredText(font, page, width / 2, navY + (rowHeight() - 8) / 2, theme.palette.textDim());
            }
            // Separator between the configuration area and the control buttons (Done / Cancel).
            int sepY = doneY - (gap() + SEPARATOR_SPACE) / 2;
            graphics.fill(contentX, sepY, contentX + contentWidth, sepY + 1, (0xCC << 24) | (theme.palette.accentDeep() & 0x00FFFFFF));
            graphics.fill(contentX, sepY + 1, contentX + contentWidth, sepY + 2, (0x66 << 24) | (theme.palette.glow() & 0x00FFFFFF));
        } catch (Exception e) {
            ThemeManager.logRenderError("SkdSettingsScreen", e);
        }
    }

    private Component statusText() {
        if (statusOverride != null) return statusOverride;
        UserConfig user = UserConfig.getInstance();
        String raw = user.backgroundUrl == null ? "" : user.backgroundUrl.trim();
        if (raw.isEmpty()) return Component.translatable("skd_menu.settings.status.none");
        if (!TextureResolver.isValidHttpUrl(raw)) return Component.translatable("skd_menu.settings.status.failed");
        if (TextureResolver.hasFailed(raw)) return Component.translatable("skd_menu.settings.status.failed");
        if (TextureResolver.isResolved(raw)) return Component.translatable("skd_menu.settings.status.ok");
        return Component.translatable("skd_menu.settings.status.loading");
    }

    private int statusColor(ThemeConfig theme) {
        if (statusOverride != null) return theme.palette.amber();
        UserConfig user = UserConfig.getInstance();
        String raw = user.backgroundUrl == null ? "" : user.backgroundUrl.trim();
        if (raw.isEmpty()) return theme.palette.textMuted();
        if (!TextureResolver.isValidHttpUrl(raw) || TextureResolver.hasFailed(raw)) return theme.palette.amber();
        if (TextureResolver.isResolved(raw)) return theme.palette.glow();
        return theme.palette.textDim();
    }
}
