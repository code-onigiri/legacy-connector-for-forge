package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import dev.modding.legacyconnector.core.LaterVanillaItems;

/**
 * 1.12.2 mods' own plain items of later vanilla (copper ingots, raw iron, amethyst shards, ...): such an item is the vanilla item in the
 * modern game, and the vanilla item reads back to legacy code as the mod's own ({@link LaterVanillaItems}; {@link Stacks1122} converts).
 */
public final class LaterVanilla1122 {
    private LaterVanilla1122() {}

    /** Looks, names, tooltips, creative listing and eating (MCP names of 1.12.2). */
    private static final Set<String> COSMETIC = Set.of("getTranslationKey", "getUnlocalizedName", "getItemStackDisplayName", "addInformation",
            "getSubItems", "getCreativeTab", "getCreativeTabs", "isInCreativeTab", "getRarity", "getForgeRarity", "hasEffect", "onItemUseFinish",
            "onFoodEaten", "getMaxItemUseDuration", "getItemUseAction", "toString");

    public static final LaterVanillaItems<Item> ITEMS = new LaterVanillaItems<>(LaterVanilla1122::had, COSMETIC);

    private static Set<net.minecraft.world.item.Item> had;

    /** Whether 1.12.2 had this modern vanilla item: one of its {@code Items} constants, or a subtype of one (dyes, fish, ...). */
    private static synchronized boolean had(net.minecraft.world.item.Item modern) {
        if (had == null) {
            Set<net.minecraft.world.item.Item> out = Collections.newSetFromMap(new IdentityHashMap<>());
            Vanilla1122.ensureLoaded();
            for (var f : legacyconnector.v1_12_2.net.minecraft.init.Items.class.getFields()) {
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) || !Item.class.isAssignableFrom(f.getType())) continue;
                try {
                    Item i = (Item) f.get(null);
                    if (i != null && i.mcc$vanillaModern != null) out.add(i.mcc$vanillaModern);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    // a constant that does not resolve has no counterpart to protect
                }
            }
            had = out;
        }
        return had.contains(modern) || Vanilla1122.legacyVariant(modern) != null;
    }

    /** Called for every mod item registered (not item blocks). */
    static void consider(Item item) {
        if (item == null || item.mcc$vanillaModern != null || item.getHasSubtypes() || item.isDamageable()) return;
        if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemBlock) return;
        if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFood food && food.mcc$potionEffect() != null) return;
        var name = item.getRegistryName();
        if (name == null) return;
        try {
            ITEMS.consider(item, name.toString());
        } catch (RuntimeException | LinkageError e) {
            // stays the mod's item
        }
    }
}
