package dev.modding.legacyconnector.compat.jei;

import dev.modding.legacyconnector.v1_12_2.bridge.FluidBridge1122;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;
import dev.modding.legacyconnector.v1_7_10.client.RenderContext;

/** JEI 4 renderers used by legacy screens. */
public final class Jei1122Renderers {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/JEI1122");
    private static boolean warned;

    private Jei1122Renderers() {}

    public static void item(int x, int y, legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
        var gui = RenderContext.gui();
        if (gui == null || stack == null || stack.isEmpty()) return;
        var modern = Stacks1122.toModern(stack);
        gui.renderItem(modern, x, y);
        gui.renderItemDecorations(net.minecraft.client.Minecraft.getInstance().font, modern, x, y);
    }

    public static void fluid(int x, int y, int width, int height, int capacityMb, legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack stack) {
        var gui = RenderContext.gui();
        if (gui == null || stack == null || stack.amount <= 0 || width <= 0 || height <= 0) return;
        try {
            var modern = FluidBridge1122.toModern(stack);
            if (modern == null || modern.isEmpty()) return;
            var ext = net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions.of(modern.getFluid());
            var still = ext.getStillTexture(modern);
            if (still == null) return;
            var sprite = net.minecraft.client.Minecraft.getInstance().getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS).apply(still);
            int tint = ext.getTintColor(modern);
            float r = ((tint >> 16) & 255) / 255F, g = ((tint >> 8) & 255) / 255F, b = (tint & 255) / 255F;
            float a = ((tint >>> 24) & 255) / 255F;
            if (a == 0) a = 1;
            int fill = (int) Math.min(height, Math.max(1L, (long) stack.amount * height / Math.max(1, capacityMb)));
            gui.enableScissor(x, y + height - fill, x + width, y + height);
            try {
                for (int ty = y + height - 16; ty > y + height - fill - 16; ty -= 16)
                    for (int tx = x; tx < x + width; tx += 16) gui.blit(tx, ty, 0, 16, 16, sprite, r, g, b, a);
            } finally {
                gui.disableScissor();
            }
        } catch (RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                LOG.warn("A 1.12.2 JEI fluid renderer failed to draw: {}", e.toString());
            }
        }
    }
}
