package com.skd.menu;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Resolves an image reference (mod asset identifier, filesystem path, or http(s) URL)
 * into a registered {@link Identifier} usable with {@code GuiGraphicsExtractor.blit}.
 */
public class TextureResolver {
    private static final Logger LOGGER = SkdMenu.LOGGER;
    /** Downloads never block the render thread and never keep more than this many bytes in memory. */
    private static final long MAX_DOWNLOAD_BYTES = 20L * 1024L * 1024L;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(8);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
        .connectTimeout(CONNECT_TIMEOUT)
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();
    private static final AtomicInteger COUNTER = new AtomicInteger();

    private static final Map<String, Identifier> RESOLVED = new ConcurrentHashMap<>();
    private static final Map<String, int[]> DIMENSIONS = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> DOWNLOADING = new ConcurrentHashMap<>();
    /** Refs that already failed; retrying them every frame would spam the log and the network. */
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private TextureResolver() {}

    /** Returns the registered texture identifier for {@code ref}, or null if not yet available (e.g. URL still downloading). */
    public static Identifier resolve(String ref) {
        if (ref == null || ref.isBlank()) return null;

        // Called every frame for backgrounds/logos, so a successful resolution short-circuits everything below.
        Identifier cached = RESOLVED.get(ref);
        if (cached != null) return cached;

        if (isHttpUrl(ref)) return resolveHttp(ref);

        // Filesystem path takes priority (matches the pre-existing custom_panorama loader behavior);
        // falls back to a mod asset / resource pack identifier (e.g. "skd_menu:textures/gui/x.png").
        Identifier fromFile = resolveFile(ref);
        if (fromFile != null) return fromFile;

        try {
            Identifier id = Identifier.parse(ref);
            cacheDimensionsFromIdentifier(ref, id);
            RESOLVED.put(ref, id);
            return id;
        } catch (Exception e) {
            return null;
        }
    }

    /** Returns [width, height] for {@code ref}, or null if not yet available. */
    public static int[] dimensions(String ref) {
        if (ref == null || ref.isBlank()) return null;
        resolve(ref);
        return DIMENSIONS.get(ref);
    }

    private static boolean isHttpUrl(String ref) {
        return ref.regionMatches(true, 0, "http://", 0, 7)
            || ref.regionMatches(true, 0, "https://", 0, 8);
    }

    /** Strict http(s) validation used by user settings: only absolute http/https URLs with a host. */
    public static boolean isValidHttpUrl(String ref) {
        if (ref == null) return false;
        String value = ref.trim();
        if (value.isEmpty()) return false;
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            boolean http = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            return http && uri.getHost() != null && !uri.getHost().isBlank();
        } catch (Exception e) {
            return false;
        }
    }

    /** Whether this reference is still being downloaded in the background. */
    public static boolean isLoading(String ref) {
        return ref != null && DOWNLOADING.containsKey(ref);
    }

    /** Whether this reference has already been resolved to a registered texture. */
    public static boolean isResolved(String ref) {
        return ref != null && RESOLVED.containsKey(ref);
    }

    /** Whether loading this reference failed permanently for the current session (until invalidated). */
    public static boolean hasFailed(String ref) {
        return ref != null && FAILED.contains(ref);
    }

    /** Drops the cached result (success or failure) for one reference so it can be loaded again. */
    public static void invalidate(String ref) {
        if (ref == null || ref.isBlank()) return;
        RESOLVED.remove(ref);
        DIMENSIONS.remove(ref);
        DOWNLOADING.remove(ref);
        FAILED.remove(ref);
        WARNED.remove(ref);
    }

    private static Identifier resolveHttp(String ref) {
        if (FAILED.contains(ref)) return null;
        if (Boolean.TRUE.equals(DOWNLOADING.putIfAbsent(ref, Boolean.TRUE))) return null;

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(ref))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        } catch (Exception e) {
            fail(ref, "Invalid texture URL " + ref, e);
            return null;
        }

        HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream())
            .thenAccept(response -> {
                try (InputStream is = response.body()) {
                    if (response.statusCode() / 100 != 2) {
                        fail(ref, "Failed to download texture " + ref + ": HTTP " + response.statusCode(), null);
                        return;
                    }
                    long declared = response.headers().firstValueAsLong("Content-Length").orElse(-1L);
                    if (declared > MAX_DOWNLOAD_BYTES) {
                        fail(ref, "Texture " + ref + " is too large (" + declared + " bytes, limit " + MAX_DOWNLOAD_BYTES + ")", null);
                        return;
                    }
                    byte[] bytes = readLimited(is, MAX_DOWNLOAD_BYTES);
                    // NativeImage decode is safe off-thread, but registering a GPU texture is not:
                    // GL calls must run on the render thread, or they silently fail (wrong GL context).
                    NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
                    Minecraft.getInstance().execute(() -> {
                        try {
                            registerImage(ref, image);
                            FAILED.remove(ref);
                        } catch (Exception e) {
                            fail(ref, "Failed to register texture from " + ref, e);
                        } finally {
                            DOWNLOADING.remove(ref);
                        }
                    });
                } catch (Exception e) {
                    fail(ref, "Failed to decode texture from " + ref, e);
                }
            }).exceptionally(e -> {
                fail(ref, "Failed to download texture " + ref, e);
                return null;
            });

        return null;
    }

    private static byte[] readLimited(InputStream in, long maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new IOException("Download exceeds the " + maxBytes + " byte limit");
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static void fail(String ref, String message, Throwable error) {
        FAILED.add(ref);
        DOWNLOADING.remove(ref);
        if (WARNED.add(ref)) {
            if (error != null) LOGGER.warn(message, error);
            else LOGGER.warn(message);
        }
    }

    private static Identifier resolveFile(String ref) {
        Path path;
        try {
            path = Path.of(ref);
        } catch (Exception e) {
            return null; // not valid filesystem path syntax - likely a "modid:path" asset identifier
        }
        if (!Files.exists(path)) return null;
        try (InputStream is = Files.newInputStream(path)) {
            return registerImage(ref, NativeImage.read(is));
        } catch (Exception e) {
            LOGGER.warn("Failed to load texture from {}", ref, e);
            return null;
        }
    }

    private static Identifier registerImage(String ref, NativeImage image) {
        Identifier id = Identifier.fromNamespaceAndPath(SkdMenu.MODID, "dynamic/" + COUNTER.incrementAndGet());
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> ref, image));
        DIMENSIONS.put(ref, new int[]{image.getWidth(), image.getHeight()});
        RESOLVED.put(ref, id);
        return id;
    }

    private static void cacheDimensionsFromIdentifier(String ref, Identifier id) {
        if (DIMENSIONS.containsKey(ref)) return;
        // Try classpath first — always available, reload-independent
        try {
            String path = "/assets/" + id.getNamespace() + "/" + id.getPath();
            try (InputStream is = TextureResolver.class.getResourceAsStream(path)) {
                if (is != null) {
                    try (NativeImage image = NativeImage.read(is)) {
                        DIMENSIONS.put(ref, new int[]{image.getWidth(), image.getHeight()});
                        return;
                    }
                }
            }
        } catch (Exception ignored) {}
        // Fall back to ResourceManager (may be empty during a reload)
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(id).orElse(null);
            if (resource == null) return;
            try (InputStream is = resource.open(); NativeImage image = NativeImage.read(is)) {
                DIMENSIONS.put(ref, new int[]{image.getWidth(), image.getHeight()});
            }
        } catch (Exception ignored) {}
    }

    /** Loads a raw {@link NativeImage} from a mod asset identifier or filesystem path (no registration/caching). */
    public static NativeImage loadNativeImage(String ref) {
        try {
            Path fp = Path.of(ref);
            if (Files.exists(fp)) {
                try (InputStream is = Files.newInputStream(fp)) { return NativeImage.read(is); }
            }
        } catch (Exception ignored) {}
        try {
            Identifier loc = Identifier.parse(ref);
            var res = Minecraft.getInstance().getResourceManager().getResource(loc).orElse(null);
            if (res != null) {
                try (InputStream is = res.open()) { return NativeImage.read(is); }
            }
        } catch (Exception ignored) {}
        return null;
    }
}
