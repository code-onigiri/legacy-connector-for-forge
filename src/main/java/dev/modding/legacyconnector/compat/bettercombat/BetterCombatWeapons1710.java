package dev.modding.legacyconnector.compat.bettercombat;

import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;

/** The 1.7.10 weapons for {@link BetterCombatWeapons}: by legacy class ({@code ItemSword}, {@code ItemAxe}, {@code ItemPickaxe}; mod subclasses inherit). */
public final class BetterCombatWeapons1710 {
    private BetterCombatWeapons1710() {}

    public static int contribute(Map<String, Supplier<byte[]>> out) {
        if (!BetterCombatWeapons.enabled()) return 0;
        int n = 0;
        for (net.minecraft.world.item.Item modern : BuiltInRegistries.ITEM) {
            if (!(modern instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyItemAdapter holder)) continue;
            if (!(holder.legacyItem() instanceof Item item)) continue;
            String kind = item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemSword ? "sword"
                    : item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemAxe ? "axe"
                    : item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemPickaxe ? "pickaxe" : null;
            if (kind == null) continue;
            BetterCombatWeapons.add(out, BuiltInRegistries.ITEM.getKey(modern).toString(), kind);
            n++;
        }
        return n;
    }
}
