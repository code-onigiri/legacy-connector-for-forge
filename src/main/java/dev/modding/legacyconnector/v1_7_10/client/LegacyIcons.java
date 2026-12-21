package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.LoggerFactory;

/**
 * 1.7.10's {@code textures/gui/icons.png} (crosshair, hearts, armor, air, food, experience bar, jump bar). Vanilla replaced the
 * sheet with separate HUD sprites in 1.20.2, but mods that draw their own health bar or read these icons still blit from it, so
 * it is composed once from the modern sprites at the old positions and registered under the old name.
 */
public final class LegacyIcons {
    public static final ResourceLocation LOCATION = new ResourceLocation("minecraft", "textures/gui/icons.png");
    private static boolean done;
    /** Sprites found by the build under way. */
    private static int found;

    private LegacyIcons() {}

    /**
     * In Minecraft 1.20.1, vanilla still ships {@code minecraft:textures/gui/icons.png} natively
     * (the sheet was only split into HUD sprites in 1.20.2). Do not overwrite it with an empty dynamic texture.
     */
    public static void ensure() {
        done = true;
    }

    private static void put(NativeImage sheet, String hudSprite, int x, int y) {
        ResourceLocation file = new ResourceLocation("minecraft", "textures/gui/sprites/hud/" + hudSprite + ".png");
        var resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) return;
        try (InputStream in = resource.get().open(); NativeImage sprite = NativeImage.read(in)) {
            sprite.copyRect(sheet, 0, 0, x, y, Math.min(sprite.getWidth(), 256 - x), Math.min(sprite.getHeight(), 256 - y), false, false);
            found++;
        } catch (java.io.IOException | RuntimeException e) {
            // a sprite this version of the game does not have leaves its place empty
        }
    }
}
