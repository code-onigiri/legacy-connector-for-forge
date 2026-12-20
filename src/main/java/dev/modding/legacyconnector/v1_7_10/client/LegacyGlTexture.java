package dev.modding.legacyconnector.v1_7_10.client;

import java.io.IOException;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * A legacy texture object ({@code SimpleTexture}, a mod's own {@code AbstractTexture} subclass, a downloaded skin...) as a modern
 * texture: registering it runs the object's legacy {@code loadTexture} (which reads its images and uploads them itself), and
 * binding it binds the GL texture the legacy object owns, so modern draws of its location show what the mod uploaded.
 */
public class LegacyGlTexture extends AbstractTexture {
    private final ITextureObject legacy;

    public LegacyGlTexture(ITextureObject legacy) {
        this.legacy = legacy;
    }

    /** The wrapper for a legacy object: a ticking one (an atlas with animated sprites) is ticked by the modern texture manager, as 1.7.10 did. */
    public static LegacyGlTexture of(ITextureObject legacy) {
        return legacy instanceof legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.ITickableTextureObject ? new Ticking(legacy) : new LegacyGlTexture(legacy);
    }

    /** A legacy {@code ITickableTextureObject}: ticked once per client tick. */
    public static final class Ticking extends LegacyGlTexture implements net.minecraft.client.renderer.texture.Tickable {
        private boolean failed;

        Ticking(ITextureObject legacy) {
            super(legacy);
        }

        @Override
        public void tick() {
            if (failed) return;
            try {
                ((legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.ITickableTextureObject) legacy()).tick();
            } catch (RuntimeException | LinkageError e) {
                failed = true; // per-tick: report once and stop ticking this texture
                org.slf4j.LoggerFactory.getLogger("LegacyConnector").warn("Ticking texture {} failed; it stops animating", legacy().getClass().getName(), e);
            }
        }
    }

    public ITextureObject legacy() {
        return legacy;
    }

    /** 1.7.10 loaded (and on a resource reload re-loaded) texture objects with the mods' resource manager. */
    @Override
    public void load(ResourceManager resourceManager) throws IOException {
        legacy.loadTexture(legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft().getResourceManager());
    }

    /** The legacy object's current texture (it may replace it, e.g. a skin uploaded once its download finished). */
    @Override
    public int getId() {
        return legacy.getGlTextureId();
    }

    @Override
    public void releaseId() {
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.AbstractTexture texture) {
            if (com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) texture.deleteGlTexture();
            else com.mojang.blaze3d.systems.RenderSystem.recordRenderCall(texture::deleteGlTexture);
        }
    }
}
