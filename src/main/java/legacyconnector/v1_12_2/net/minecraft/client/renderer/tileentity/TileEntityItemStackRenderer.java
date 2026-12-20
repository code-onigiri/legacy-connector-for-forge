package legacyconnector.v1_12_2.net.minecraft.client.renderer.tileentity;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/** Draws items whose model is "built in" (Item.setTileEntityItemStackRenderer); the base renderer draws the tile entity registered for the item, as Forge's did. */
public class TileEntityItemStackRenderer {
    /** The game's own renderer; {@link #instance} starts as it and mods replace the field by a wrapper (Botania's pylon). */
    public static final TileEntityItemStackRenderer mcc$default = new TileEntityItemStackRenderer();
    public static TileEntityItemStackRenderer instance = mcc$default;

    public void renderByItem(ItemStack itemStackIn) {
        if (dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b.ITEM_RENDER_STACK.listed()) dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b.fire(dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b.ITEM_RENDER_STACK, itemStackIn); // coremod hook site (no-op unless listed)
        renderByItem(itemStackIn, 1.0F);
    }

    /** Forge's base renderer: the tile entity renderer of the class registered for the item (ForgeHooksClient.registerTESRItemStack). */
    public void renderByItem(ItemStack itemStackIn, float partialTicks) {
        dev.modding.legacyconnector.v1_12_2.client.LegacyItemStackRenderer1122.drawRegisteredTile(itemStackIn);
    }
}
