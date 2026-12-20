package dev.modding.legacyconnector.api.internal;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.api.LegacyToolMaterials.Material;
import dev.modding.legacyconnector.api.LegacyVersion;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;

/** {@code LegacyToolMaterials}: the shims' tool material enums as plain data. */
public final class ToolViews {
    private ToolViews() {}

    public static List<Material> of(LegacyVersion version) {
        if (version == null) return List.of();
        List<Material> out = new ArrayList<>();
        switch (version) {
            case V1_7_10, V1_6_4, V1_5_2, V1_4_7, V1_2_5, V1_7_2 -> {
                for (var m : legacyconnector.v1_7_10.net.minecraft.item.Item.ToolMaterial.values()) {
                    out.add(new Material(m.name(), m.getHarvestLevel(), m.getMaxUses(), m.getEfficiencyOnProperMaterial(), m.getDamageVsEntity(),
                            m.getEnchantability(), repair1710(m)));
                }
            }
            case V1_12_2, V1_11_2 -> {
                for (var m : legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial.values()) {
                    ItemStack repair = ItemStack.EMPTY;
                    try {
                        var legacy = m.getRepairItemStack();
                        if (legacy != null && !legacy.isEmpty()) repair = Stacks1122.toModern(legacy);
                    } catch (RuntimeException | LinkageError e) {
                        // a repair stack of a modded item that is not registered yet
                    }
                    out.add(new Material(m.name(), m.getHarvestLevel(), m.getMaxUses(), m.getEfficiency(), m.getAttackDamage(), m.getEnchantability(), repair));
                }
            }
            default -> {}
        }
        return List.copyOf(out);
    }

    private static ItemStack repair1710(legacyconnector.v1_7_10.net.minecraft.item.Item.ToolMaterial m) {
        try {
            var legacy = m.getRepairItemStack();
            if (legacy == null || legacy.getItem() == null) return ItemStack.EMPTY;
            ItemStack modern = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$toModern(legacy);
            return modern == null ? ItemStack.EMPTY : modern;
        } catch (RuntimeException | LinkageError e) {
            return ItemStack.EMPTY;
        }
    }
}
