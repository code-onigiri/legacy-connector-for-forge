package dev.modding.legacyconnector.v1_7_10.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Positions of legacy icons (modern sprite ids) in the block atlas: {minU, maxU, minV, maxV, width, height}. */
public final class AtlasUV {
    private static final Map<String, float[]> CACHE = new ConcurrentHashMap<>();
    private static volatile TextureAtlas cachedAtlas;
    /** Moves on whenever the positions may have changed; a sprite keeps its UVs together with the generation they came from. */
    private static volatile int generation = 1;

    /** UVs a sprite remembers, with the {@link #generation} they belong to. */
    public record Slot(int generation, String spriteId, float[] uv) {}

    private AtlasUV() {}

    /** The atlas was (re)stitched: sprite positions changed. */
    public static void invalidate() {
        generation++;
        CACHE.clear();
    }

    /**
     * {@link #of}, remembered in the caller's slot while the atlas is the same (per-vertex UV getters ask several times a quad). A
     * failed lookup is not remembered (the atlas may still be stitching), as in {@link #of}.
     */
    public static Slot of(String spriteId, Slot slot) {
        TextureAtlas atlas = dev.modding.legacyconnector.core.client.StitchedAtlases.blocks();
        if (slot != null && atlas == cachedAtlas && slot.generation() == generation && java.util.Objects.equals(slot.spriteId(), spriteId)) return slot;
        int gen = generation;
        float[] uv = of(spriteId);
        if (uv == null) return null;
        // tagged with the generation read before the lookup: if the atlas was rebuilt or invalidated meanwhile, the next call looks up again
        return new Slot(gen, spriteId, uv);
    }

    public static float[] of(String spriteId) {
        if (spriteId == null) return null;
        // the atlas as stitched: the model manager refuses (with an exception per call) until the first reload has finished, and
        // TextureStitchEvent.Post handlers read their icons' UVs inside that reload
        TextureAtlas atlas = dev.modding.legacyconnector.core.client.StitchedAtlases.blocks();
        if (atlas == null) return null;
        if (atlas != cachedAtlas) {
            generation++;
            CACHE.clear(); // resources reloaded: the atlas was rebuilt
            cachedAtlas = atlas;
        }
        return CACHE.computeIfAbsent(spriteId, id -> {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null) return null;
            net.minecraft.client.renderer.texture.TextureAtlasSprite sprite;
            try {
                sprite = atlas.getSprite(rl);
            } catch (IllegalStateException e) {
                return null; // the atlas is still being stitched (TextureStitchEvent.Post runs before it is ready)
            }
            if (sprite == null) return null; // Forge 1.20.1 has no missing sprite until the first stitch.
            var c = sprite.contents();
            return new float[] {sprite.getU0(), sprite.getU1(), sprite.getV0(), sprite.getV1(), c.width(), c.height()};
        });
    }
}
