package dev.modding.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemFood;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;

/** Resolve legacy food values against the actual stack after mods have initialized. */
final class LegacyFood1122 {
    private static final java.util.Set<Class<?>> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Food1122");

    private LegacyFood1122() {}

    static FoodProperties properties(Item item, ItemStack stack) {
        FoodProperties base = stack.getItem().getFoodProperties();
        if (base == null || !(item instanceof ItemFood food)) return base;
        try {
            var view = Stacks1122.fromModern(stack);
            int nutrition = food.getHealAmount(view);
            float modifier = food.getSaturationModifier(view);
            var builder = new FoodProperties.Builder().nutrition(nutrition).saturationMod(modifier);
            if (base.isMeat()) builder.meat();
            if (base.canAlwaysEat()) builder.alwaysEat();
            if (base.isFastFood()) builder.fast();
            for (var eff : base.getEffects()) {
                var inst = eff.getFirst();
                float prob = eff.getSecond();
                builder.effect(() -> new net.minecraft.world.effect.MobEffectInstance(inst), prob);
            }
            return builder.build();
        } catch (RuntimeException | LinkageError e) {
            if (REPORTED.add(item.getClass())) LOG.warn("Could not read runtime food values of {}; using constructor defaults: {}", item.getRegistryName(), e.toString());
            return base;
        }
    }
}
