package dev.modding.legacyconnector.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * The framebuffer legacy code has bound right now, as a {@link RenderTarget} the game can draw into: a mod that drew a second view the old way
 * bound its own framebuffer object (often a raw one, made with {@code glGenFramebuffers}) and set the viewport, then asked the game to draw the
 * world. This target borrows that framebuffer: its id, the viewport's size, and the depth texture attached to it (when one is a texture, for the
 * passes that read depth). It owns no GL object: resizing, creating and deleting do nothing.
 */
public final class BoundGlTarget extends RenderTarget {
    private BoundGlTarget(int id, int width, int height, int depthTexture) {
        super(true);
        this.frameBufferId = id;
        this.width = this.viewWidth = width;
        this.height = this.viewHeight = height;
        this.depthBufferId = depthTexture;
    }

    /** The bound draw framebuffer with the current viewport's size; null when that is the game's main target or nothing usable is bound. */
    public static BoundGlTarget current() {
        int id = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        var main = net.minecraft.client.Minecraft.getInstance().getMainRenderTarget();
        if (id == 0 || main != null && id == main.frameBufferId) return null;
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int width = viewport[2], height = viewport[3];
        if (width <= 0 || height <= 0) return null;
        int depth = 0;
        int type = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE);
        if (type == GL11.GL_TEXTURE) {
            depth = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
        }
        return new BoundGlTarget(id, width, height, depth);
    }

    @Override
    public void resize(int width, int height, boolean clearError) {
    }

    @Override
    public void createBuffers(int width, int height, boolean clearError) {
    }

    @Override
    public void destroyBuffers() {
    }
}
