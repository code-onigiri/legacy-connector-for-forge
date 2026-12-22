package dev.modding.legacyconnector.v1_7_10.client;

import dev.modding.legacyconnector.v1_7_10.adapter.LegacyItemHolder;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * What draws a 1.7.10 item whose model is {@code builtin/entity} (Forge IItemRenderers, block rendering handlers, icons that depend on the
 * stack) or a chest. Forge 1.20.1 asks for it in the item's constructor, before the item knows its legacy item: looked up when drawing.
 */
public final class ItemExtensions1710 implements IClientItemExtensions {
    private static LegacyItemRenderer items;
    private static LegacyChestItemRenderer chests;

    private final LegacyItemHolder item;

    public ItemExtensions1710(LegacyItemHolder item) {
        this.item = item;
    }

    @Override
    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        if (item.legacyItem() instanceof ItemBlock ib && ib.mcc$block() != null && Client1710.isChestStyle(ib.mcc$block())) {
            if (chests == null) chests = new LegacyChestItemRenderer();
            return chests;
        }
        if (items == null) items = new LegacyItemRenderer();
        return items;
    }
}
