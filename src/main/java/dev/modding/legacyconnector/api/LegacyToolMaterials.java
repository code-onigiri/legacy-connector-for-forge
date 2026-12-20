package dev.modding.legacyconnector.api;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.api.internal.ToolViews;

/**
 * The tool materials of legacy mods as data (added in API 0.4): {@code Item.ToolMaterial} including the constants mods added with
 * {@code EnumHelper.addToolMaterial} (1.4.7 to 1.7.10) and the 1.12.2 {@code ToolMaterial}s (also additions). Valid from phase
 * {@link LegacyPhase#REGISTERED} on; a mod that adds its material later is not in an earlier answer. The list is a snapshot: the materials
 * can still be changed by legacy code.
 *
 * <p>Versions: 1.7.10, 1.6.4, 1.5.2, 1.4.7 and 1.2.5 share the 1.7.10 shim's enum (the same answer for each); 1.12.2 has its own. Beta 1.7.3 has
 * a fixed vanilla enum mods cannot extend, and Forge 1.20.1 mods use the native {@code Tier} (both answer empty). The vanilla materials
 * (wood, stone, iron, diamond or emerald, gold) are in the list, first, so a caller can leave them out by name.
 */
public final class LegacyToolMaterials {
    private LegacyToolMaterials() {}

    /**
     * One material. {@code harvestLevel} is the legacy level (0 wood/gold, 1 stone, 2 iron, 3 diamond, higher for mod materials), {@code uses}
     * the durability, {@code efficiency} the mining speed, {@code damage} the attack bonus ({@code 0} where the version has none),
     * {@code repairItem} the stack that repairs tools of it, or {@link ItemStack#EMPTY} when none is set.
     */
    public record Material(String name, int harvestLevel, int uses, float efficiency, float damage, int enchantability, ItemStack repairItem) {}

    /** The tool materials of the version, vanilla first, in registration order. Empty for versions without them. */
    public static List<Material> of(LegacyVersion version) {
        return ToolViews.of(version);
    }
}
