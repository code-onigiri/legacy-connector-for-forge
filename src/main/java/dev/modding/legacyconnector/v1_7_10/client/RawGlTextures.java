package dev.modding.legacyconnector.v1_7_10.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Legacy mods that make their own OpenGL textures (JourneyMap's map tiles, font and icon sheets) bind them by id. The
 * emulated renderer draws by texture location, so each id used this way gets a location backed by that GL texture.
 */
public final class RawGlTextures {
    private static final Map<Integer, ResourceLocation> BY_ID = new ConcurrentHashMap<>();

    private RawGlTextures() {}

    /** A GL texture id that belongs to a known location: binding the id by number draws with that location again. */
    public static void remember(int glId, ResourceLocation rl) {
        BY_ID.putIfAbsent(glId, rl);
    }

    /** The location drawing with the given GL texture (render thread). */
    public static ResourceLocation location(int glId) {
        ResourceLocation known = BY_ID.get(glId);
        // a mod making its textures while it loads (OpenComputers' font): registered by the first bind after the game has its texture manager
        if (Minecraft.getInstance().getTextureManager() == null) return known != null ? known : new ResourceLocation("legacyconnector", "gl/" + glId);
        // GL reuses freed ids: the font sheet's id, freed by a resource reload, came back as DragonAPI's ChromatiCraft Lexicon
        // background and the remembered location drew the font atlas over the book. A location counts only while its texture
        // still has this id.
        if (known != null && currentId(known) == glId) return known;
        ResourceLocation rl = new ResourceLocation("legacyconnector", "gl/" + glId);
        var textures = Minecraft.getInstance().getTextureManager();
        if (!(textures.getTexture(rl, null) instanceof Raw)) textures.register(rl, new Raw(glId));
        BY_ID.put(glId, rl);
        return rl;
    }

    private static int currentId(ResourceLocation rl) {
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(rl, null);
        if (texture == null) return -1;
        if (texture instanceof Raw raw) return raw.rawId;
        try {
            return texture.getId();
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private static final class Raw extends AbstractTexture {
        final int rawId;

        Raw(int glId) {
            this.id = glId;
            this.rawId = glId;
        }

        @Override
        public void load(ResourceManager manager) {
        }

        @Override
        public void releaseId() {
            // the mod owns the GL texture
        }

        @Override
        public void close() {
        }
    }
}
