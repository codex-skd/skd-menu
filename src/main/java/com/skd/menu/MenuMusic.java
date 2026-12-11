package com.skd.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Plays the active theme's menu music instead of the vanilla menu track. Hooks NeoForge's
 * {@link SelectMusicEvent}, so the vanilla music manager does the actual playback: it follows the
 * Minecraft music volume slider, stops when a world loads and restarts the track after a short pause.
 *
 * <p>Only active in menus without a world behind them, for the screens listed in the theme's
 * {@code music.screens}, and when {@code menuMusic} is enabled in {@code user.json}.
 */
@EventBusSubscriber(modid = SkdMenu.MODID, value = Dist.CLIENT)
public final class MenuMusic {
    private static final Random RANDOM = new Random();
    /** Track chosen for the current menu session; kept stable so the music manager does not switch tracks. */
    private static Identifier chosen;
    private static boolean warned;
    private static boolean logged;

    private MenuMusic() {}

    @SubscribeEvent
    static void onSelectMusic(SelectMusicEvent event) {
        try {
            Music music = pick();
            if (music != null) event.overrideMusic(music);
        } catch (Exception e) {
            if (!warned) {
                warned = true;
                SkdMenu.LOGGER.warn("Theme music failed, keeping vanilla music", e);
            }
        }
    }

    private static Music pick() {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.gui.screen();
        if (screen == null || mc.level != null) {
            chosen = null;
            return null;
        }
        if (!UserConfig.getInstance().menuMusic) return null;

        ThemeConfig theme = ThemeManager.activeThemeForScreen(screen);
        if (theme == null || theme.music == null || theme.music.tracks.isEmpty()) return null;
        if (!theme.music.screens.contains(ThemeManager.classify(screen))) return null;

        if (chosen == null) {
            List<Identifier> ids = new ArrayList<>();
            for (String track : theme.music.tracks) {
                Identifier id = Identifier.tryParse(track);
                if (id != null) ids.add(id);
            }
            if (ids.isEmpty()) return null;
            chosen = ids.get(RANDOM.nextInt(ids.size()));
        }
        // Log once the resource reload is over: before that the sound event is not registered yet.
        if (!logged && mc.gui.overlay() == null) {
            logged = true;
            if (mc.getSoundManager().getSoundEvent(chosen) != null) {
                SkdMenu.LOGGER.info("Menu music selected: {} on {} (musicVolume={})", chosen,
                    screen.getClass().getSimpleName(),
                    mc.options.getFinalSoundSourceVolume(net.minecraft.sounds.SoundSource.MUSIC));
            } else {
                SkdMenu.LOGGER.warn("Menu music sound event {} is not registered (screen {})", chosen,
                    screen.getClass().getSimpleName());
            }
        }
        SoundEvent sound = new SoundEvent(chosen, Optional.empty());
        // Short random pause between repetitions (1-3 s), replacing whatever menu track is playing.
        return new Music(Holder.direct(sound), 20, 60, true);
    }
}
