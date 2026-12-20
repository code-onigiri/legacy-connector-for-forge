package legacyconnector.v1_7_10.forestry.api.core;

import legacyconnector.v1_7_10.cpw.mods.fml.common.FMLLog;
import legacyconnector.v1_7_10.cpw.mods.fml.common.registry.GameRegistry;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.apache.logging.log4j.Level;

/**
 * Forestry 2 and 3's item lookup for add-ons ({@code ItemInterface.getItem("beeswax")}), removed from the Forestry 4 API this shim
 * otherwise follows. Forestry read the {@code ForestryItem} field of that name; the names are Forestry's item names, which the Forestry
 * bridge registers as {@code Forestry:<name>} (the Forestry Community Edition item that replaced it). As in Forestry, an unknown name logs a
 * warning and gives null.
 */
public class ItemInterface {
    public static ItemStack getItem(String ident) {
        Item item = GameRegistry.findItem("Forestry", ident);
        if (item != null) return new ItemStack(item);
        Block block = GameRegistry.findBlock("Forestry", ident);
        if (block != null) return new ItemStack(block);
        FMLLog.log(Level.WARN, "Could not retrieve Forestry item identified by: %s", ident);
        return null;
    }
}
