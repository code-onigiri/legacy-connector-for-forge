package dev.modding.legacyconnector.compat.tinkers;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Compat label, keyed by mod id {@code tconstruct}: the {@code Stats} tag of Tinkers' Construct 1.12.2 as a view of the {@code InfiTool} tag of a
 * 1.7.10 tool, on the scale of {@link TinkersStats1710}. {@code InfiTool} is the only place these numbers are kept.
 */
final class ToolStats1710 {
    static final String INFI = "InfiTool";
    static final String STATS = "Stats";

    private ToolStats1710() {}

    /** Makes {@code Stats} say what {@code InfiTool} says. */
    static void show(CompoundTag tag) {
        CompoundTag infi = tag.getCompound(INFI);
        CompoundTag stats = tag.getCompound(STATS);
        stats.putInt("Durability", infi.getInt("TotalDurability"));
        stats.putInt("HarvestLevel", infi.getInt("HarvestLevel"));
        stats.putFloat("MiningSpeed", infi.getInt("MiningSpeed") / 100.0F);
        stats.putFloat("Attack", infi.getInt("Attack") * 2.0F);
        stats.putInt("FreeModifiers", infi.getInt("Modifiers"));
        if (!stats.contains("AttackSpeedMultiplier")) stats.putFloat("AttackSpeedMultiplier", 1.0F); // 1.7.10 has none: it stays here
        if (infi.getBoolean("Broken")) stats.putBoolean("Broken", true);
        else stats.remove("Broken");
        tag.put(STATS, stats);
    }

    /** Writes what 1.12.2 code changed in {@code Stats} into {@code InfiTool}; numbers that say the same are left alone. */
    static void keep(CompoundTag tag) {
        if (!tag.contains(INFI, Tag.TAG_COMPOUND) || !tag.contains(STATS, Tag.TAG_COMPOUND)) return;
        CompoundTag infi = tag.getCompound(INFI);
        CompoundTag stats = tag.getCompound(STATS);
        int total = infi.getInt("TotalDurability"), wanted = Math.max(1, stats.getInt("Durability"));
        if (stats.contains("Durability") && wanted != Math.max(1, total)) {
            // 1.7.10's modifiers work the total out again as (base + bonus) * (1 + mod): the difference goes into the bonus
            float mod = Math.max(0.01F, 1.0F + infi.getFloat("ModDurability"));
            infi.putInt("BonusDurability", infi.getInt("BonusDurability") + Math.round((wanted - total) / mod));
            infi.putInt("TotalDurability", wanted);
        }
        if (stats.contains("HarvestLevel")) set(infi, "HarvestLevel", stats.getInt("HarvestLevel"));
        if (stats.contains("MiningSpeed")) set(infi, "MiningSpeed", Math.round(stats.getFloat("MiningSpeed") * 100.0F));
        if (stats.contains("Attack")) set(infi, "Attack", Math.round(stats.getFloat("Attack") / 2.0F));
        if (stats.contains("FreeModifiers")) set(infi, "Modifiers", stats.getInt("FreeModifiers"));
        if (stats.getBoolean("Broken") != infi.getBoolean("Broken")) infi.putBoolean("Broken", stats.getBoolean("Broken"));
    }

    private static void set(CompoundTag tag, String key, int value) {
        if (tag.getInt(key) != value) tag.putInt(key, value);
    }
}
