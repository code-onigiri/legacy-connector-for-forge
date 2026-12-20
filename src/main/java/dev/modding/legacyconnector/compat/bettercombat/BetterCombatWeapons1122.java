package dev.modding.legacyconnector.compat.bettercombat;

import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.modding.legacyconnector.v1_12_2.bridge.ItemBridge1122;

/** The 1.12.2 weapons for {@link BetterCombatWeapons}: by legacy class, every subtype item. */
public final class BetterCombatWeapons1122 {
    private BetterCombatWeapons1122() {}

    public static int contribute(Map<String, Supplier<byte[]>> out) {
        if (!BetterCombatWeapons.enabled()) return 0;
        int n = 0;
        for (Item item : ItemBridge1122.modItems()) {
            String kind = item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSword ? "sword"
                    : item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemAxe ? "axe"
                    : item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemPickaxe ? "pickaxe" : null;
            if (kind == null) continue;
            for (var modern : ItemBridge1122.variants(item).values()) {
                BetterCombatWeapons.add(out, BuiltInRegistries.ITEM.getKey(modern).toString(), kind);
                n++;
            }
        }
        return n;
    }
}
