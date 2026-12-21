package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.LoggerFactory;

/**
 * 1.7.10's {@code textures/gui/widgets.png} (hotbar, hotbar selection, the three button states). Vanilla split the sheet into GUI
 * sprites in 1.20.2, but legacy buttons, sliders and check boxes ({@code GuiUtils.drawContinuousTexturedBox}) still blit from it,
 * so it is composed once from the modern sprites at the old positions and registered under the old name.
 */
public final class LegacyWidgets {
    public static final ResourceLocation LOCATION = new ResourceLocation("minecraft", "textures/gui/widgets.png");
    private static boolean done;

    private LegacyWidgets() {}

    /**
     * In Minecraft 1.20.1, vanilla still ships {@code minecraft:textures/gui/widgets.png} natively
     * (the sheet was only split into GUI sprites in 1.20.2). Composing from 1.20.2+ sprites here
     * would overwrite the vanilla sheet with a blank transparent texture and make all UI buttons invisible.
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
