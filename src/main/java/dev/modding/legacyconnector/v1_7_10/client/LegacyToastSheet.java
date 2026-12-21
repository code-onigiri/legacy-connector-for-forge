package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.LoggerFactory;

/**
 * The 1.12 {@code textures/gui/toasts.png}: 160x32 toast backgrounds, advancement at y 0, recipe at 32, system at 64, tutorial at 96, the tutorial icons from (176, 0).
 * Vanilla made them GUI sprites in 1.20.2; legacy toasts (Wizardry's handbook toast) still blit from the sheet and drew the missing
 * texture, so it is composed once from the modern sprites at the old positions and registered under the old name.
 */
public final class LegacyToastSheet {
    public static final ResourceLocation LOCATION = new ResourceLocation("minecraft", "textures/gui/toasts.png");
    private static boolean done;

    private LegacyToastSheet() {}

    /**
     * In Minecraft 1.20.1, vanilla still ships {@code minecraft:textures/gui/toasts.png} natively
     * (split into GUI sprites in 1.20.2). Do not overwrite it with an empty dynamic texture.
     */
    public static void ensure() {
        done = true;
    }

    private static void put(NativeImage sheet, String sprite, int x, int y) {
        ResourceLocation file = new ResourceLocation("minecraft", "textures/gui/sprites/" + sprite + ".png");
        var resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) return;
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            image.copyRect(sheet, 0, 0, x, y, Math.min(image.getWidth(), 256 - x), Math.min(image.getHeight(), 256 - y), false, false);
        } catch (java.io.IOException | RuntimeException e) {
            // a sprite this version of the game does not have leaves its place empty
        }
    }
}
