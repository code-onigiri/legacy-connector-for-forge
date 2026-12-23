package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import dev.modding.legacyconnector.compat.jdk.ResourceCompat;
import dev.modding.legacyconnector.core.Ids;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Legacy texture references that name a classpath file rather than an asset: {@code new ResourceLocation("/Reika/RotaryCraft/
 * Textures/GUI/dropgui-nei.png")} (domain {@code minecraft}, path with a leading slash and upper case), as Reika's NEI handlers
 * return from {@code getGuiTexture()}. 1.7.10 accepted any string as a location (its resource manager simply found nothing at
 * {@code assets/minecraft//Reika/...}); the modern game rejects the empty path segment in every resource pack, once per pack and
 * per frame. Such a path is read from the mods' class path instead (the loader keeps files outside {@code assets/} at their
 * original names) and registered once as a dynamic texture under {@code legacyconnector:classpath/<normalized path>}; a file that
 * does not exist gets the missing texture under that name, so the lookup is never repeated.
 */
public final class ClasspathTextures {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Textures");
    private static final Map<String, ResourceLocation> LOCATIONS = new ConcurrentHashMap<>();
    /** Locations loaded (or found missing) already; the value is never retried. */
    private static final Set<ResourceLocation> DONE = ConcurrentHashMap.newKeySet();
    /** Locations whose image was found and is registered. */
    private static final Set<ResourceLocation> LOADED = ConcurrentHashMap.newKeySet();
    /** Locations waiting for the render thread. */
    private static final Set<ResourceLocation> QUEUED = ConcurrentHashMap.newKeySet();

    private ClasspathTextures() {}

    /** True for a legacy path naming a classpath file (leading slash) rather than an asset of a domain. */
    public static boolean isClasspath(String path) {
        return path != null && path.startsWith("/");
    }

    /** The modern location of a classpath texture path; PNG files are loaded (once, on the render thread). */
    public static ResourceLocation location(String path) {
        ResourceLocation rl = LOCATIONS.computeIfAbsent(path, ClasspathTextures::name);
        if (path.regionMatches(true, path.length() - 4, ".png", 0, 4)) ensure(rl, path);
        return rl;
    }

    private static ResourceLocation name(String path) {
        ArrayDeque<String> parts = new ArrayDeque<>();
        for (String part : Ids.normalizePath(path).split("/")) {
            if (part.isEmpty() || part.equals(".")) continue;
            if (part.equals("..")) {
                parts.pollLast();
                continue;
            }
            parts.addLast(part);
        }
        String joined = String.join("/", parts);
        return new ResourceLocation("legacyconnector", "classpath/" + (joined.isEmpty() ? "unnamed" : joined));
    }

    private static void ensure(ResourceLocation rl, String path) {
        ensure(rl, path, null);
    }

    private interface Opener {
        InputStream open() throws Exception;
    }

    private static void ensure(ResourceLocation rl, String path, Opener opener) {
        if (DONE.contains(rl)) return;
        if (!RenderSystem.isOnRenderThread()) {
            if (QUEUED.add(rl)) RenderSystem.recordRenderCall(() -> {
                QUEUED.remove(rl);
                ensure(rl, path, opener);
            });
            return;
        }
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc == null) return;
        var manager = mc.getTextureManager();
        if (manager == null || !DONE.add(rl)) return;
        // a legacy texture object registered under this name (TextureManager#loadTexture) stays
        if (manager.getTexture(rl, null) != null) {
            LOADED.add(rl);
            return;
        }
        NativeImage image = opener == null ? read(path) : read(path, opener);
        if (image == null) {
            LOG.warn(opener == null ? "A legacy texture names the class path file {}, which no mod contains" : "The mod-served legacy texture {} was not found", path);
            manager.register(rl, MissingTextureAtlasSprite.getTexture());
            return;
        }
        manager.register(rl, new DynamicTexture(image));
        LOADED.add(rl);
    }

    /**
     * A texture of a domain that a mod serves itself: 1.7.10 mods put their own manager into the resource manager's
     * {@code domainResourceManagers} (DragonAPI's {@code DirectResourceManager} answers {@code custom_path:Reika/...} from the class path),
     * and the game's texture loading asked it. The modern game knows nothing of it, so the image is read through that manager and
     * registered once under {@code legacyconnector:domain/<domain>/<path>}. The same holds for a file the game does not have that a
     * legacy pack has: one a mod added at run time ({@code reloadResourcePack}, {@code defaultResourcePacks}) or a mod's custom pack
     * ({@code getCustomResourcePackClass}: Fisk's Heroes serves its HeroPacks' textures so); 1.7.10 served those at once, the modern
     * game only from its next resource reload. Null when neither applies (an ordinary asset).
     */
    public static ResourceLocation modServed(String domain, String path) {
        if (domain == null || path == null || !path.regionMatches(true, path.length() - 4, ".png", 0, 4)) return null;
        var legacy = new legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation(domain, path);
        Opener opener;
        legacyconnector.v1_7_10.net.minecraft.client.resources.IResourceManager own = modManager(domain);
        if (own != null) {
            opener = () -> own.getResource(legacy).getInputStream();
        } else {
            legacyconnector.v1_7_10.net.minecraft.client.resources.IResourcePack pack = legacyPackOnly(domain, path, legacy);
            if (pack == null) return kept(domain + ":" + path);
            opener = () -> pack.getInputStream(legacy);
        }
        String key = domain + ":" + path;
        ResourceLocation rl = LOCATIONS.computeIfAbsent(key, k -> {
            ResourceLocation named = name("/" + Ids.namespace(domain) + "/" + path);
            return new ResourceLocation("legacyconnector", "domain/" + named.getPath().substring("classpath/".length()));
        });
        ensure(rl, key, opener);
        return rl;
    }

    /**
     * The texture read earlier from a pack that no longer has the file, or null. 1.7.10 kept a loaded texture under its location until the next
     * resource reload, so a mod may load its pack's textures at start and then drop the files (#151: a mod forgets its add-on packs' files when a
     * world starts). A file the game has itself is the game's.
     */
    static ResourceLocation kept(String key) {
        ResourceLocation rl = LOCATIONS.get(key);
        return rl != null && LOADED.contains(rl) && !Boolean.TRUE.equals(GAME_HAS.get(key)) ? rl : null;
    }

    /** Test access: {@code key} was read and registered as {@code rl}; {@code gameHas} is what the game answered for it. */
    static void mcc$loadedForTest(String key, ResourceLocation rl, boolean gameHas) {
        LOCATIONS.put(key, rl);
        LOADED.add(rl);
        GAME_HAS.put(key, gameHas);
    }

    /** "domain:path" -> when a texture was last found in no legacy pack the game lacks it from; asked again after {@link #RECHECK_MS}. */
    private static final Map<String, Long> NOT_IN_PACKS = new ConcurrentHashMap<>();
    private static final long RECHECK_MS = 5000;
    /** "domain:path" -> whether the game itself has the file. */
    private static final Map<String, Boolean> GAME_HAS = new ConcurrentHashMap<>();

    /** The legacy pack that has {@code path} when the game does not (newest first: runtime packs, then mods' custom packs), or null. */
    private static legacyconnector.v1_7_10.net.minecraft.client.resources.IResourcePack legacyPackOnly(String domain, String path,
            legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation legacy) {
        String key = domain + ":" + path;
        Long missed = NOT_IN_PACKS.get(key);
        if (missed != null && System.currentTimeMillis() - missed < RECHECK_MS) return null;
        try {
            boolean gameHas = GAME_HAS.computeIfAbsent(key, k -> {
                var mc = net.minecraft.client.Minecraft.getInstance();
                // a 1.4.7 sheet bound as "/eloraam/machine/machine1.png" is "minecraft:/eloraam/...": without its leading slash, as
                // TextureLocations.modern reads it (the packs log "Invalid segment ''" for a path that starts with one)
                String p = Ids.normalizePath(path);
                while (p.startsWith("/")) p = p.substring(1);
                ResourceLocation rl = ResourceLocation.tryBuild(Ids.namespace(domain), p);
                return mc == null || rl == null || mc.getResourceManager().getResource(rl).isPresent();
            });
            if (gameHas) return null;
            var game = legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft().getResourceManager();
            if (game instanceof legacyconnector.v1_7_10.net.minecraft.client.resources.SimpleReloadableResourceManager s
                    && s.domainResourceManagers.get(domain) instanceof legacyconnector.v1_7_10.net.minecraft.client.resources.FallbackResourceManager packs) {
                var found = packs.mcc$packWith(legacy);
                if (found != null) return found;
            }
            var added = LegacyResourcePacks.injected();
            for (int i = added.size() - 1; i >= 0; i--) {
                try {
                    if (added.get(i).resourceExists(legacy)) return added.get(i);
                } catch (RuntimeException | LinkageError ignored) {
                    // a broken pack serves nothing
                }
            }
            var custom = dev.modding.legacyconnector.v1_7_10.LegacyModPacks.customPackWith(legacy);
            if (custom != null) return custom;
        } catch (RuntimeException | LinkageError e) {
            return null; // no legacy client (server, or before it exists)
        }
        NOT_IN_PACKS.put(key, System.currentTimeMillis());
        return null;
    }

    /**
     * A pack was added to {@code domain} at run time: the game is asked again which files it has, and the domain's textures that were
     * read from packs already are read again, under the same names (legacy locations keep the modern name they map to), from the packs
     * as they are now (a reloaded pack's edited files).
     */
    public static void forgetDomain(String domain) {
        String prefix = domain + ":";
        GAME_HAS.keySet().removeIf(k -> k.startsWith(prefix));
        NOT_IN_PACKS.keySet().removeIf(k -> k.startsWith(prefix));
        for (var e : LOCATIONS.entrySet()) {
            if (!e.getKey().startsWith(prefix) || !DONE.contains(e.getValue())) continue;
            String path = e.getKey().substring(prefix.length());
            ResourceLocation rl = e.getValue();
            RenderSystem.recordRenderCall(() -> {
                var legacy = new legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation(domain, path);
                if (modManager(domain) != null) return; // a mod's own manager: it answers as before
                var pack = legacyPackOnly(domain, path, legacy);
                if (pack == null) return; // the game has the file now, or nothing does: the texture read before stays
                var mc = net.minecraft.client.Minecraft.getInstance();
                if (mc == null || mc.getTextureManager() == null) return;
                mc.getTextureManager().release(rl); // the name is the layer's own: the image read before goes
                DONE.remove(rl);
                LOADED.remove(rl);
                ensure(rl, e.getKey(), () -> pack.getInputStream(legacy));
            });
        }
    }

    /** The manager a mod installed for {@code domain}, or null (none, or one of the layer's own per-domain managers). */
    private static legacyconnector.v1_7_10.net.minecraft.client.resources.IResourceManager modManager(String domain) {
        try {
            var game = legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft().getResourceManager();
            if (!(game instanceof legacyconnector.v1_7_10.net.minecraft.client.resources.SimpleReloadableResourceManager s)) return null;
            Object own = s.domainResourceManagers.get(domain);
            if (own == game || own instanceof legacyconnector.v1_7_10.net.minecraft.client.resources.FallbackResourceManager) return null;
            return own instanceof legacyconnector.v1_7_10.net.minecraft.client.resources.IResourceManager m ? m : null;
        } catch (RuntimeException | LinkageError e) {
            return null; // no legacy client (server, or before it exists)
        }
    }

    /** The class path file {@code path} names (a texture pack's {@code getResourceAsStream}), or null. */
    public static InputStream open(String path) {
        String name = path;
        while (name.startsWith("/")) name = name.substring(1);
        ClassLoader[] loaders = {Thread.currentThread().getContextClassLoader(), ClasspathTextures.class.getClassLoader()};
        for (ClassLoader loader : loaders) {
            if (loader == null) continue;
            InputStream in = ResourceCompat.getResourceAsStream(loader, name);
            if (in != null) return in;
        }
        return null;
    }

    private static NativeImage read(String path, Opener opener) {
        try (InputStream in = opener.open()) {
            return in == null ? null : NativeImage.read(in);
        } catch (Exception e) {
            LOG.warn("Reading the legacy texture {} failed: {}", path, e.toString());
            return null;
        }
    }

    private static NativeImage read(String path) {
        String name = path;
        while (name.startsWith("/")) name = name.substring(1);
        ClassLoader[] loaders = {Thread.currentThread().getContextClassLoader(), ClasspathTextures.class.getClassLoader()};
        for (ClassLoader loader : loaders) {
            if (loader == null) continue;
            try (InputStream in = ResourceCompat.getResourceAsStream(loader, name)) {
                if (in != null) return NativeImage.read(in);
            } catch (Exception e) {
                LOG.warn("Reading the legacy texture {} failed: {}", path, e.toString());
                return null;
            }
        }
        return null;
    }
}
