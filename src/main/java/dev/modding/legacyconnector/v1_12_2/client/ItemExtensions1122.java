package dev.modding.legacyconnector.v1_12_2.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** What draws a 1.12.2 item whose model is built in, and the font of its tooltip and count (Forge's {@code Item.getFontRenderer}). */
public final class ItemExtensions1122 implements IClientItemExtensions {
    public static final ItemExtensions1122 INSTANCE = new ItemExtensions1122();
    private static LegacyItemStackRenderer1122 renderer;

    private ItemExtensions1122() {}

    @Override
    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        if (renderer == null) renderer = new LegacyItemStackRenderer1122();
        return renderer;
    }

    @Override
    public Font getFont(ItemStack stack, FontContext context) {
        return LegacyFont1122.forItem(stack);
    }
}
