package com.skd.menu;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Makes title-screen widgets added by other mods editable (hide / move) like SKD's own buttons.
 *
 * <p>The originals are kept (their click behaviour belongs to the other mod) and only hidden/moved from
 * user.json overrides. Ids are {@code ext:<class name>} with {@code #2}, {@code #3}... on duplicates.
 * Many mods add their widgets in a {@link ScreenEvent.Init.Post} listener, which runs after
 * {@code TitleScreen.init()}; so detection runs both at the end of the mixin's init hook and again from a
 * lowest-priority Init.Post listener. Widgets already handled are skipped.
 */
@EventBusSubscriber(modid = SkdMenu.MODID, value = Dist.CLIENT)
public final class ForeignWidgets {
    private static Screen currentScreen;
    private static int lastSeenSize = -1;
    private static final Set<AbstractWidget> HANDLED = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<String, Integer> OCCURRENCES = new HashMap<>();
    /** Every widget present when SKD finished its own init pass (vanilla ones, SKD's own and early foreign ones). */
    private static final Set<AbstractWidget> KNOWN = Collections.newSetFromMap(new IdentityHashMap<>());

    private ForeignWidgets() {}

    /** Starts a new detection round for a freshly initialised title screen. */
    public static void begin(Screen screen) {
        currentScreen = screen;
        lastSeenSize = -1;
        HANDLED.clear();
        KNOWN.clear();
        OCCURRENCES.clear();
        UserConfig.clearForeignButtons();
    }

    /**
     * Called at the very end of SKD's init pass: remembers every widget that exists by then. Whatever shows
     * up later (typically a mod's {@link ScreenEvent.Init.Post} listener, which may add plain buttons that
     * SKD never had the chance to hide) is a foreign widget, whatever its class.
     */
    public static void snapshot(TitleScreen screen) {
        for (Renderable r : screen.renderables) {
            if (r instanceof AbstractWidget w) KNOWN.add(w);
        }
        SkdMenu.LOGGER.info("Title screen renderables after SKD init: {}", screen.renderables.stream()
            .map(r -> r.getClass().getName()).toList());
    }

    public static boolean isForeign(AbstractWidget widget) {
        return HANDLED.contains(widget);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onInitPost(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen screen)) return;
        if (!Config.ENABLE_MOD.getAsBoolean()) return;
        try {
            // A screen rebuilt without going through the mixin (should not happen) starts its own round.
            if (currentScreen != screen) begin(screen);
            collectLate(screen);
            SkdMenu.LOGGER.info("Title screen renderables after Init.Post: {} (children: {})",
                screen.renderables.stream().map(r -> r.getClass().getName()).toList(),
                screen.children().stream().map(c -> c.getClass().getName()).toList());
        } catch (Exception e) {
            SkdMenu.LOGGER.warn("Failed to process foreign title-screen widgets", e);
        }
    }

    /**
     * Some mods (e.g. Moonlight-based config buttons) add their widget only after the first render/tick,
     * well after {@code Init.Post}. A cheap per-frame check picks up anything new on the title screen.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRenderPre(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof TitleScreen screen)) return;
        if (screen != currentScreen || !Config.ENABLE_MOD.getAsBoolean()) return;
        int size = screen.renderables.size() + screen.children().size();
        if (size == lastSeenSize) return;
        lastSeenSize = size;
        try {
            collectLate(screen);
            for (GuiEventListener child : screen.children()) {
                if (child instanceof AbstractWidget w && !HANDLED.contains(w) && !KNOWN.contains(w)) {
                    register(screen, UserConfig.getInstance(), w);
                }
            }
        } catch (Exception e) {
            SkdMenu.LOGGER.warn("Failed to process late title-screen widgets", e);
        }
    }

    /**
     * Init pass: registers the non-button widgets other mods added during {@code TitleScreen.init()}
     * (plain {@code Button}/{@code SpriteIconButton} instances are handled by SKD's own hide-and-recreate).
     */
    public static void collect(TitleScreen screen) {
        UserConfig user = UserConfig.getInstance();
        for (Renderable r : screen.renderables) {
            if (!(r instanceof AbstractWidget w)) continue;
            if (HANDLED.contains(w)) continue;
            if (w instanceof Button || w instanceof SpriteIconButton) continue;
            register(screen, user, w);
        }
    }

    /** Post-init pass: any widget that did not exist at the end of SKD's init is foreign, buttons included. */
    private static void collectLate(TitleScreen screen) {
        UserConfig user = UserConfig.getInstance();
        for (Renderable r : screen.renderables) {
            if (!(r instanceof AbstractWidget w)) continue;
            if (HANDLED.contains(w) || KNOWN.contains(w)) continue;
            register(screen, user, w);
        }
    }

    private static void register(TitleScreen screen, UserConfig user, AbstractWidget w) {
        String baseId = UserConfig.FOREIGN_PREFIX + w.getClass().getName();
        int occurrence = OCCURRENCES.merge(baseId, 1, Integer::sum);
        String id = occurrence == 1 ? baseId : baseId + "#" + occurrence;
        String message = message(w);
        String label = label(message, w.getClass().getName());

        int widgetWidth = Math.max(0, w.getWidth());
        int widgetHeight = Math.max(0, w.getHeight());
        int defaultX = clampOnScreen(w.getX(), widgetWidth, screen.width);
        int defaultY = clampOnScreen(w.getY(), widgetHeight, screen.height);
        boolean userPositioned = user.hasButtonPosition(id);
        int x = defaultX;
        int y = defaultY;

        SkdMenu.LOGGER.info("Foreign title-screen widget {} ({}) at {},{} size {}x{} message='{}'",
            id, w.getClass().getName(), defaultX, defaultY, widgetWidth, widgetHeight, message);

        if (userPositioned) {
            UserConfig.ButtonOverride override = user.buttonOverride(id);
            x = clampOnScreen(percentToPixels(override.x, screen.width), widgetWidth, screen.width);
            y = clampOnScreen(percentToPixels(override.y, screen.height), widgetHeight, screen.height);
            w.setX(x);
            w.setY(y);
        }
        if (user.isButtonHidden(id)) {
            w.visible = false;
            w.active = false;
        }

        HANDLED.add(w);
        UserConfig.registerForeignButton(id, label);
        ButtonLayout.record(new ButtonLayout.Built(id, x, y, widgetWidth, widgetHeight,
            defaultX, defaultY, userPositioned, label));
    }

    /** Full, whitespace-normalized message of a foreign widget (empty when it has no usable text). */
    private static String message(AbstractWidget widget) {
        try {
            Component message = widget.getMessage();
            if (message != null) return message.getString().replaceAll("\\s+", " ").trim();
        } catch (Exception ignored) {}
        return "";
    }

    /** Short human-readable name for a foreign widget: its message when it has one, else the class name. */
    private static String label(String message, String className) {
        String text = message == null ? "" : message;
        if (text.isEmpty()) {
            int dot = className.lastIndexOf('.');
            text = dot >= 0 ? className.substring(dot + 1) : className;
        }
        return text.length() > 24 ? text.substring(0, 23) + "…" : text;
    }

    private static int percentToPixels(float percent, int total) {
        return Math.round(percent / 100f * total);
    }

    private static int clampOnScreen(int pos, int size, int screenTotal) {
        return Math.max(0, Math.min(pos, Math.max(0, screenTotal - size)));
    }
}
