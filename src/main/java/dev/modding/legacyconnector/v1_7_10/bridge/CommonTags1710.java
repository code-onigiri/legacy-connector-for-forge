package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.boss.IBossDisplayData;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.modding.legacyconnector.core.LegacyConfig;
import dev.modding.legacyconnector.core.tags.CommonTagRules;
import dev.modding.legacyconnector.core.tags.LegacyProbe;
import dev.modding.legacyconnector.core.tags.TagFiles;
import dev.modding.legacyconnector.v1_7_10.entity.LegacyHosts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common ({@code c:}) and vanilla category tags of 1.7.10 content that the legacy objects imply: bosses, undead and arthropod mobs, foods,
 * tool kinds, buckets and fluids (see {@link CommonTagRules}). Written into the generated data pack ({@code tags.common.enabled}); the vanilla tags
 * are not bound while mods load, so nothing here reads a tag.
 */
public final class CommonTags1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Tags");

    private CommonTags1710() {}

    public static void contribute(Map<String, Supplier<byte[]>> out) {
        if (!LegacyConfig.commonTags()) return;
        Map<String, Set<String>> entities = new LinkedHashMap<>();
        Map<String, Set<String>> items = new LinkedHashMap<>();
        Map<String, Set<String>> fluids = new LinkedHashMap<>();
        try {
            entities(entities);
        } catch (RuntimeException | LinkageError e) {
            dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("1.7.10 entity tags", null, e);
        }
        try {
            items(items);
        } catch (RuntimeException | LinkageError e) {
            dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("1.7.10 item tags", null, e);
        }
        try {
            fluids(fluids);
        } catch (RuntimeException | LinkageError e) {
            dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("1.7.10 fluid tags", null, e);
        }
        entities.forEach((t, ids) -> TagFiles.add(out, "entity_type", t, ids));
        items.forEach((t, ids) -> TagFiles.add(out, "item", t, ids));
        fluids.forEach((t, ids) -> TagFiles.add(out, "fluid", t, ids));
        LOG.info("1.7.10 common tags: {} entity type tag(s), {} item tag(s), {} fluid tag(s)", entities.size(), items.size(), fluids.size());
    }

    private static void add(Map<String, Set<String>> tags, String tag, String id) {
        tags.computeIfAbsent(tag, k -> new LinkedHashSet<>()).add(id);
    }

    private static void entities(Map<String, Set<String>> tags) {
        for (LegacyHosts.Info info : LegacyHosts.all()) {
            Class<?> cls = info.legacyClass();
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(info.type()).toString();
            String attribute = null;
            boolean breathes = false;
            if (info.kind().living() && EntityLivingBase.class.isAssignableFrom(cls)) {
                Object blank = LegacyProbe.blank(cls);
                if (blank instanceof EntityLivingBase living) {
                    if (LegacyProbe.declaresBelow(cls, EntityLivingBase.class, "getCreatureAttribute")) {
                        try {
                            attribute = living.getCreatureAttribute().name();
                        } catch (RuntimeException | LinkageError e) {
                            // a method that needs its world: no category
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
            }
            boolean waterMob = legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityWaterMob.class.isAssignableFrom(cls);
            for (String t : CommonTagRules.entityTags(IBossDisplayData.class.isAssignableFrom(cls), attribute, waterMob, breathes)) add(tags, t, id);
        }
    }

    private static String idOf(ItemStack stack) {
        try {
            var modern = stack.mcc$modern();
            if (modern == null || modern.isEmpty()) return null;
            return BuiltInRegistries.ITEM.getKey(modern.getItem()).toString();
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static void items(Map<String, Set<String>> tags) {
        for (net.minecraft.world.item.Item modern : BuiltInRegistries.ITEM) {
            if (!(modern instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyItemAdapter holder)) continue;
            if (!(holder.legacyItem() instanceof Item item)) continue;
            String id = BuiltInRegistries.ITEM.getKey(modern).toString();
            if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemFood) add(tags, "c:foods", id);
            if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemShears) add(tags, "c:tools/shear", id);
            if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBow) {
                add(tags, "c:tools/bow", id);
                add(tags, "c:tools/ranged_weapon", id);
            }
            if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemFishingRod) add(tags, "c:tools/fishing_rod", id);
            if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemFlintAndSteel) add(tags, "c:tools/igniter", id);
            if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemSword || item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemAxe) {
                add(tags, "c:tools/melee_weapon", id);
            }
            if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBucket) add(tags, "c:buckets", id);
            if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemPickaxe || toolClasses(item).contains("pickaxe")) {
                add(tags, "c:tools/mining_tool", id);
            }
        }
        smeltedMeat(tags);
        buckets(tags);
    }

    private static Set<String> toolClasses(Item item) {
        try {
            return item.getToolClasses(new ItemStack(item, 1, 0));
        } catch (RuntimeException | LinkageError e) {
            return Set.of(); // a tool that needs a world or a stack to say what it is
        }
    }

    /** Wolf meat that smelts into another food: the raw and the cooked meat (the only reliable sign the legacy data has). */
    private static void smeltedMeat(Map<String, Set<String>> tags) {
        Map<?, ?> smelting = legacyconnector.v1_7_10.net.minecraft.item.crafting.FurnaceRecipes.smelting().getSmeltingList();
        for (var e : new ArrayList<>(smelting.entrySet())) {
            if (!(e.getKey() instanceof ItemStack in) || !(e.getValue() instanceof ItemStack result)) continue;
            if (!(in.getItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemFood raw) || !raw.isWolfsFavoriteMeat()) continue;
            if (!(result.getItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemFood cooked)) continue;
            String rawId = idOf(in);
            String cookedId = idOf(result);
            if (rawId == null || cookedId == null || rawId.startsWith("minecraft:") || rawId.equals(cookedId)) continue;
            add(tags, "c:foods/raw_meat", rawId);
            if (!cookedId.startsWith("minecraft:")) add(tags, "c:foods/cooked_meat", cookedId);
        }
    }

    /** The filled containers mods registered with {@code FluidContainerRegistry}: buckets (an empty bucket, or an {@code ItemBucket}), and milk buckets. */
    private static void buckets(Map<String, Set<String>> tags) {
        var emptyBucket = legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidContainerRegistry.EMPTY_BUCKET.getItem();
        for (var data : legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidContainerRegistry.getRegisteredFluidContainerData()) {
            if (data == null || data.filledContainer == null) continue;
            boolean bucket = data.filledContainer.getItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBucket
                    || data.emptyContainer != null && data.emptyContainer.getItem() == emptyBucket;
            String id = idOf(data.filledContainer);
            if (!bucket || id == null || id.startsWith("minecraft:")) continue;
            add(tags, "c:buckets", id);
            if (data.fluid != null && data.fluid.getFluid() != null && "milk".equals(data.fluid.getFluid().getName())) add(tags, "c:buckets/milk", id);
        }
    }

    private static void fluids(Map<String, Set<String>> tags) {
        for (var e : FluidBridge.modernFluids().entrySet()) {
            String name = e.getKey();
            if (name.equals("water") || name.equals("lava")) continue;
            var legacy = legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidRegistry.getFluid(name);
            if (legacy == null) continue;
            String id = BuiltInRegistries.FLUID.getKey(e.getValue()).toString();
            for (String t : CommonTagRules.fluidTags(name, legacy.isGaseous())) add(tags, t, id);
        }
    }
}
