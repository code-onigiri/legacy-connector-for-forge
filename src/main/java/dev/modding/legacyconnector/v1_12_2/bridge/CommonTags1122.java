package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.modding.legacyconnector.core.LegacyConfig;
import dev.modding.legacyconnector.core.tags.CommonTagRules;
import dev.modding.legacyconnector.core.tags.LegacyProbe;
import dev.modding.legacyconnector.core.tags.TagFiles;
import dev.modding.legacyconnector.v1_12_2.entity.Hosts1122;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common ({@code c:}) and vanilla category tags of 1.12.2 content that the legacy objects imply: bosses ({@code isNonBoss() == false}), undead,
 * arthropod and illager mobs ({@code getCreatureAttribute()}), foods, tool kinds, buckets and fluids (see {@link CommonTagRules}); the 1.7.10
 * counterpart is {@code CommonTags1710}. Written into the generated data pack ({@code tags.common.enabled}).
 */
public final class CommonTags1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Tags");

    private CommonTags1122() {}

    public static void contribute(Map<String, Supplier<byte[]>> out) {
        if (!LegacyConfig.commonTags()) return;
        Map<String, Set<String>> entities = new LinkedHashMap<>();
        Map<String, Set<String>> items = new LinkedHashMap<>();
        Map<String, Set<String>> fluids = new LinkedHashMap<>();
        try {
            entities(entities);
        } catch (RuntimeException | LinkageError e) {
            dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("1.12.2 entity tags", null, e);
        }
        try {
            items(items);
        } catch (RuntimeException | LinkageError e) {
            dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("1.12.2 item tags", null, e);
        }
        try {
            fluids(fluids);
        } catch (RuntimeException | LinkageError e) {
            dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("1.12.2 fluid tags", null, e);
        }
        entities.forEach((t, ids) -> TagFiles.add(out, "entity_type", t, ids));
        items.forEach((t, ids) -> TagFiles.add(out, "item", t, ids));
        fluids.forEach((t, ids) -> TagFiles.add(out, "fluid", t, ids));
        LOG.info("1.12.2 common tags: {} entity type tag(s), {} item tag(s), {} fluid tag(s)", entities.size(), items.size(), fluids.size());
    }

    private static void add(Map<String, Set<String>> tags, String tag, String id) {
        tags.computeIfAbsent(tag, k -> new LinkedHashSet<>()).add(id);
    }

    private static void entities(Map<String, Set<String>> tags) {
        for (Hosts1122.Info info : Hosts1122.all()) {
            Class<?> cls = info.legacyClass();
            if (!Entity.class.isAssignableFrom(cls)) continue;
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(info.type()).toString();
            boolean boss = false;
            String attribute = null;
            boolean breathes = false;
            Object blank = LegacyProbe.blank(cls);
            if (blank instanceof Entity entity && LegacyProbe.declaresBelow(cls, Entity.class, "isNonBoss")) {
                try {
                    boss = !entity.isNonBoss();
                } catch (RuntimeException | LinkageError e) {
                    // a method that needs its world: not a boss
                }
            }
            if (blank instanceof EntityLivingBase living && info.kind().living()) {
                if (LegacyProbe.declaresBelow(cls, EntityLivingBase.class, "getCreatureAttribute")) {
                    try {
                        attribute = living.getCreatureAttribute().name();
                    } catch (RuntimeException | LinkageError e) {
                        // as above
                    }
                }
                if (LegacyProbe.declaresBelow(cls, EntityLivingBase.class, "canBreatheUnderwater")) {
                    try {
                        breathes = living.canBreatheUnderwater();
                    } catch (RuntimeException | LinkageError e) {
                        // as above
                    }
                }
            }
            boolean waterMob = legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityWaterMob.class.isAssignableFrom(cls);
            for (String t : CommonTagRules.entityTags(boss, attribute, waterMob, breathes)) add(tags, t, id);
        }
    }

    private static String idOf(ItemStack stack) {
        try {
            var modern = Stacks1122.toModern(stack);
            if (modern == null || modern.isEmpty()) return null;
            return BuiltInRegistries.ITEM.getKey(modern.getItem()).toString();
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static void items(Map<String, Set<String>> tags) {
        for (Item item : ItemBridge1122.modItems()) {
            var variants = ItemBridge1122.variants(item);
            if (variants == null || variants.isEmpty()) continue;
            Set<String> groups = new LinkedHashSet<>();
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFood) groups.add("c:foods");
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemShears) groups.add("c:tools/shear");
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemShield) groups.add("c:tools/shield");
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemBow) {
                groups.add("c:tools/bow");
                groups.add("c:tools/ranged_weapon");
            }
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFishingRod) groups.add("c:tools/fishing_rod");
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFlintAndSteel) groups.add("c:tools/igniter");
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSword || item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemAxe) {
                groups.add("c:tools/melee_weapon");
            }
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemPickaxe) groups.add("c:tools/mining_tool");
            // every 1.12 bucket: ItemBucket and Forge's universal bucket (which holds the fluid in its tag)
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemBucket
                    || item instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.UniversalBucket) groups.add("c:buckets");
            if (groups.isEmpty()) continue;
            for (var modern : variants.values()) {
                String id = BuiltInRegistries.ITEM.getKey(modern).toString();
                for (String g : groups) add(tags, g, id);
            }
        }
        smeltedMeat(tags);
    }

    /** Wolf meat that smelts into another food: the raw and the cooked meat (the only reliable sign the legacy data has). */
    private static void smeltedMeat(Map<String, Set<String>> tags) {
        Map<ItemStack, ItemStack> smelting = legacyconnector.v1_12_2.net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingList();
        for (var e : new ArrayList<>(smelting.entrySet())) {
            ItemStack in = e.getKey();
            ItemStack result = e.getValue();
            if (in == null || result == null) continue;
            if (!(in.getItem() instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFood raw) || !raw.isWolfsFavoriteMeat()) continue;
            if (!(result.getItem() instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFood)) continue;
            String rawId = idOf(in);
            String cookedId = idOf(result);
            if (rawId == null || cookedId == null || rawId.startsWith("minecraft:") || rawId.equals(cookedId)) continue;
            add(tags, "c:foods/raw_meat", rawId);
            if (!cookedId.startsWith("minecraft:")) add(tags, "c:foods/cooked_meat", cookedId);
        }
    }

    private static void fluids(Map<String, Set<String>> tags) {
        for (var e : FluidBridge1122.modernFluids().entrySet()) {
            String name = e.getKey();
            if (name.equals("water") || name.equals("lava")) continue;
            var legacy = legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry.getFluid(name);
            if (legacy == null) continue;
            for (String t : CommonTagRules.fluidTags(name, legacy.isGaseous())) {
                for (var f : e.getValue()) add(tags, t, BuiltInRegistries.FLUID.getKey(f).toString());
            }
        }
    }
}
