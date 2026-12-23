package legacyconnector.v1_12_2.net.minecraftforge.common;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.init.Items;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.stats.StatBase;
import legacyconnector.v1_12_2.net.minecraft.stats.StatList;
import legacyconnector.v1_12_2.net.minecraft.util.WeightedRandom;
import legacyconnector.v1_12_2.net.minecraft.util.WeightedRandomFishable;

/**
 * Forge 1.8.9 fishing loot lists, for the mods of that version. Additions are recorded and served to legacy code that draws from them
 * ({@link #getRandomFishable}), and modern fishing catches them too: {@code LegacyFishingLoot} swaps a catch for an
 * added entry of the same category with the share of the category's weight the entry had in 1.8.9.
 */
public class FishingHooks {
    public static final ArrayList<WeightedRandomFishable> junk = new ArrayList<>();
    public static final ArrayList<WeightedRandomFishable> treasure = new ArrayList<>();
    public static final ArrayList<WeightedRandomFishable> fish = new ArrayList<>();
    private static boolean defaults;
    /** Forge's own entries (vanilla's catches, which the modern loot tables already give). */
    private static final java.util.Set<WeightedRandomFishable> DEFAULTS = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    static {
        // mods read the lists themselves (they are public fields in Forge), so they hold Forge's entries from the start
        try {
            ensureDefaults();
        } catch (Throwable t) {
            junk.clear();
            treasure.clear();
            fish.clear();
            DEFAULTS.clear();
            defaults = false;
        }
        dev.modding.legacyconnector.v1_7_10.bridge.LegacyFishingLoot.addSource((category, random) -> {
            ItemStack caught = mcc$rollAdded(FishableCategory.values()[category], random);
            return caught == null ? null : dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.toModern(caught);
        });
    }

    private static synchronized void ensureDefaults() {
        if (defaults) return;
        defaults = true;
        junk.add(new WeightedRandomFishable(new ItemStack(Items.LEATHER_BOOTS), 10).setMaxDamagePercent(0.9F));
        junk.add(new WeightedRandomFishable(new ItemStack(Items.LEATHER), 10));
        junk.add(new WeightedRandomFishable(new ItemStack(Items.BONE), 10));
        junk.add(new WeightedRandomFishable(new ItemStack(Items.STRING), 5));
        junk.add(new WeightedRandomFishable(new ItemStack(Items.FISHING_ROD), 2).setMaxDamagePercent(0.9F));
        junk.add(new WeightedRandomFishable(new ItemStack(Items.BOWL), 10));
        junk.add(new WeightedRandomFishable(new ItemStack(Items.STICK), 5));
        junk.add(new WeightedRandomFishable(new ItemStack(Items.DYE, 10, 0), 1));
        junk.add(new WeightedRandomFishable(new ItemStack(Items.ROTTEN_FLESH), 10));
        treasure.add(new WeightedRandomFishable(new ItemStack(Items.BOW), 1).setMaxDamagePercent(0.25F).setEnchantable());
        treasure.add(new WeightedRandomFishable(new ItemStack(Items.FISHING_ROD), 1).setMaxDamagePercent(0.25F).setEnchantable());
        treasure.add(new WeightedRandomFishable(new ItemStack(Items.NAME_TAG), 1));
        treasure.add(new WeightedRandomFishable(new ItemStack(Items.SADDLE), 1));
        fish.add(new WeightedRandomFishable(new ItemStack(Items.FISH, 1, 0), 60));
        fish.add(new WeightedRandomFishable(new ItemStack(Items.FISH, 1, 1), 25));
        fish.add(new WeightedRandomFishable(new ItemStack(Items.FISH, 1, 2), 2));
        fish.add(new WeightedRandomFishable(new ItemStack(Items.FISH, 1, 3), 13));
        DEFAULTS.addAll(junk);
        DEFAULTS.addAll(treasure);
        DEFAULTS.addAll(fish);
    }

    /**
     * A catch of the category from the entries mods added, drawn with their share of the whole category's weight; null
     * when the vanilla catch stays (no additions, or the roll fell on Forge's own entries).
     */
    public static ItemStack mcc$rollAdded(FishableCategory category, Random rand) {
        List<WeightedRandomFishable> added = new ArrayList<>();
        int total = 0, addedWeight = 0;
        synchronized (FishingHooks.class) {
            for (WeightedRandomFishable w : category.list()) {
                total += w.itemWeight;
                if (!DEFAULTS.contains(w)) {
                    added.add(w);
                    addedWeight += w.itemWeight;
                }
            }
        }
        if (addedWeight <= 0 || rand.nextInt(total) >= addedWeight) return null;
        return WeightedRandom.getRandomItem(rand, added, addedWeight).getItemStack(rand);
    }

    public static ItemStack getRandomFishable(Random rand, float chance) {
        return getRandomFishable(rand, chance, 0, 0);
    }

    public static ItemStack getRandomFishable(Random rand, float chance, int luck, int speed) {
        ensureDefaults();
        FishableCategory category = getFishableCategory(chance, luck, speed);
        List<WeightedRandomFishable> list = category.list();
        synchronized (FishingHooks.class) {
            if (list.isEmpty()) return ItemStack.EMPTY;
            return WeightedRandom.getRandomItem(rand, list).getItemStack(rand);
        }
    }

    public static FishableCategory getFishableCategory(float chance, int luck, int speed) {
        float junkChance = clamp(0.1F - luck * 0.025F - speed * 0.01F);
        float treasureChance = clamp(0.05F + luck * 0.01F - speed * 0.01F);
        if (chance < junkChance) return FishableCategory.JUNK;
        if (chance < junkChance + treasureChance) return FishableCategory.TREASURE;
        return FishableCategory.FISH;
    }

    private static float clamp(float f) {
        return f < 0.0F ? 0.0F : Math.min(f, 1.0F);
    }

    public static synchronized void removeJunk(ItemStack stack) {
        ensureDefaults();
        remove(junk, stack);
    }

    public static synchronized void addJunk(WeightedRandomFishable entry) {
        ensureDefaults();
        junk.add(entry);
    }

    public static synchronized void removeTreasure(ItemStack stack) {
        ensureDefaults();
        remove(treasure, stack);
    }

    public static synchronized void addTreasure(WeightedRandomFishable entry) {
        ensureDefaults();
        treasure.add(entry);
    }

    public static synchronized void removeFish(ItemStack stack) {
        ensureDefaults();
        remove(fish, stack);
    }

    public static synchronized void addFish(WeightedRandomFishable entry) {
        ensureDefaults();
        fish.add(entry);
    }

    /** Removes the catches whose stack the predicate accepts. */
    public static synchronized void removeJunk(com.google.common.base.Predicate<ItemStack> filter) {
        ensureDefaults();
        removeIf(junk, filter);
    }

    public static synchronized void removeTreasure(com.google.common.base.Predicate<ItemStack> filter) {
        ensureDefaults();
        removeIf(treasure, filter);
    }

    public static synchronized void removeFish(com.google.common.base.Predicate<ItemStack> filter) {
        ensureDefaults();
        removeIf(fish, filter);
    }

    private static void removeIf(List<WeightedRandomFishable> list, com.google.common.base.Predicate<ItemStack> filter) {
        list.removeIf(w -> filter.apply(w.getItemStack(new Random(0))));
    }

    private static void remove(List<WeightedRandomFishable> list, ItemStack stack) {
        for (Iterator<WeightedRandomFishable> it = list.iterator(); it.hasNext();) {
            WeightedRandomFishable w = it.next();
            ItemStack s = w.getItemStack(new Random(0));
            if (ItemStack.areItemStacksEqual(s, stack) || s != null && stack != null && s.getItem() == stack.getItem() && s.getItemDamage() == stack.getItemDamage()) {
                it.remove();
            }
        }
    }

    public enum FishableCategory {
        JUNK(StatList.FISH_CAUGHT),
        TREASURE(StatList.FISH_CAUGHT),
        FISH(StatList.FISH_CAUGHT);

        public final StatBase stat;

        FishableCategory(StatBase stat) {
            this.stat = stat;
        }

        List<WeightedRandomFishable> list() {
            ensureDefaults();
            return switch (this) {
                case JUNK -> junk;
                case TREASURE -> treasure;
                case FISH -> fish;
            };
        }
    }
}
