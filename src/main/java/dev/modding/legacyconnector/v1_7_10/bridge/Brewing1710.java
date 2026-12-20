package dev.modding.legacyconnector.v1_7_10.bridge;

import dev.modding.legacyconnector.core.pack.GeneratedTranslations;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.potion.PotionEffect;
import legacyconnector.v1_7_10.net.minecraft.potion.PotionHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.brewing.IBrewingRecipe;
import org.slf4j.LoggerFactory;

/**
 * 1.7.10 brewing in the Minecraft 1.20.1 brewing stand via Forge's {@link BrewingRecipeRegistry}.
 */
public final class Brewing1710 {
    private static final String TAG = "legacyconnector:potion";
    private static final int SPLASH = 16384;
    private static final Map<Integer, Potion> VANILLA = new HashMap<>();
    private static final Map<Potion, Integer> VALUE = new HashMap<>();
    private static boolean listening;

    private Brewing1710() {}

    private static void put(int value, Potion potion) {
        VANILLA.put(value, potion);
        VALUE.putIfAbsent(potion, value);
    }

    static {
        put(0, Potions.WATER);
        put(16, Potions.AWKWARD);
        put(32, Potions.THICK);
        put(8192, Potions.MUNDANE);
        put(64, Potions.MUNDANE);
        put(8193, Potions.REGENERATION);
        put(8257, Potions.LONG_REGENERATION);
        put(8225, Potions.STRONG_REGENERATION);
        put(8194, Potions.SWIFTNESS);
        put(8258, Potions.LONG_SWIFTNESS);
        put(8226, Potions.STRONG_SWIFTNESS);
        put(8195, Potions.FIRE_RESISTANCE);
        put(8259, Potions.LONG_FIRE_RESISTANCE);
        put(8196, Potions.POISON);
        put(8260, Potions.LONG_POISON);
        put(8228, Potions.STRONG_POISON);
        put(8197, Potions.HEALING);
        put(8229, Potions.STRONG_HEALING);
        put(8198, Potions.NIGHT_VISION);
        put(8262, Potions.LONG_NIGHT_VISION);
        put(8200, Potions.WEAKNESS);
        put(8264, Potions.LONG_WEAKNESS);
        put(8201, Potions.STRENGTH);
        put(8265, Potions.LONG_STRENGTH);
        put(8233, Potions.STRONG_STRENGTH);
        put(8202, Potions.SLOWNESS);
        put(8266, Potions.LONG_SLOWNESS);
        put(8204, Potions.HARMING);
        put(8236, Potions.STRONG_HARMING);
        put(8205, Potions.WATER_BREATHING);
        put(8269, Potions.LONG_WATER_BREATHING);
        put(8206, Potions.INVISIBILITY);
        put(8270, Potions.LONG_INVISIBILITY);
    }

    public static synchronized void ensureListener() {
        if (listening) return;
        listening = true;
        GeneratedTranslations.put("en_us", "legacyconnector.potion_of", "Potion of %s");
        GeneratedTranslations.put("en_us", "legacyconnector.splash_potion_of", "Splash Potion of %s");
        BrewingRecipeRegistry.addRecipe(new LegacyBrewing());
    }

    static int valueOf(ItemStack stack) {
        boolean splash = stack.is(Items.SPLASH_POTION);
        if (!splash && !stack.is(Items.POTION)) return -1;
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG)) return tag.getInt(TAG);
        if (!PotionUtils.getCustomEffects(stack).isEmpty()) return -1;
        Potion potion = PotionUtils.getPotion(stack);
        if (potion == Potions.EMPTY) return -1;
        Integer value = VALUE.get(potion);
        return value == null ? -1 : value | (splash ? SPLASH : 0);
    }

    private static String signature(int value) {
        List<?> effects = PotionHelper.getPotionEffects(value, (value & SPLASH) != 0);
        if (effects == null || effects.isEmpty()) return null;
        List<String> parts = new ArrayList<>();
        for (Object o : effects) {
            PotionEffect e = (PotionEffect) o;
            parts.add(e.getPotionID() + ":" + e.getAmplifier() + ":" + e.getDuration());
        }
        parts.sort(null);
        return String.join(",", parts);
    }

    public static void syncCustomEffects(legacyconnector.v1_7_10.net.minecraft.item.ItemStack legacy) {
        try {
            ItemStack modern = legacy.mcc$modern();
            if (!(modern.is(Items.POTION) || modern.is(Items.SPLASH_POTION) || modern.is(Items.LINGERING_POTION))) return;
            var tag = legacy.getTagCompound();
            if (tag == null || !tag.hasKey("CustomPotionEffects", 9)) return;
            var list = tag.getTagList("CustomPotionEffects", 10);
            List<MobEffectInstance> effects = new ArrayList<>();
            for (int i = 0; i < list.tagCount(); i++) {
                var e = list.getCompoundTagAt(i);
                MobEffect effect = PotionBridge.effectOrNull(e.getByte("Id") & 0xFF);
                if (effect == null) continue;
                effects.add(new MobEffectInstance(effect, e.getInteger("Duration"), e.getByte("Amplifier"), e.getBoolean("Ambient"), true));
            }
            PotionUtils.setCustomEffects(modern, effects);
        } catch (Throwable t) {
            // best effort
        }
    }

    public static ItemStack stackOf(int value) {
        boolean splash = (value & SPLASH) != 0;
        int plain = value & ~SPLASH;
        ItemStack stack = new ItemStack(splash ? Items.SPLASH_POTION : Items.POTION);
        Potion vanilla = VANILLA.get(plain);
        String signature = vanilla == null ? signature(plain) : null;
        if (vanilla == null) {
            for (var e : VANILLA.entrySet()) {
                if (Objects.equals(signature, signature(e.getKey())) && (signature != null || (e.getKey() & 63) == (plain & 63))) {
                    vanilla = e.getValue();
                    break;
                }
            }
        }
        if (vanilla == null && signature == null) {
            int base = plain & 63;
            vanilla = plain == 0 ? Potions.WATER : base == 16 ? Potions.AWKWARD : base == 32 ? Potions.THICK : Potions.MUNDANE;
        }
        if (vanilla != null) {
            PotionUtils.setPotion(stack, vanilla);
            return stack;
        }
        List<MobEffectInstance> effects = new ArrayList<>();
        Component name = null;
        for (Object o : PotionHelper.getPotionEffects(value, splash)) {
            PotionEffect e = (PotionEffect) o;
            MobEffect effect = PotionBridge.effectOrNull(e.getPotionID());
            if (effect == null) continue;
            effects.add(new MobEffectInstance(effect, e.getDuration(), e.getAmplifier()));
            if (name == null) name = effect.getDisplayName();
        }
        if (effects.isEmpty()) {
            PotionUtils.setPotion(stack, Potions.MUNDANE);
            return stack;
        }
        PotionUtils.setCustomEffects(stack, effects);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(TAG, value);
        tag.putInt("CustomPotionColor", PotionHelper.func_77915_a(value, false) & 0xFFFFFF);
        if (name != null) {
            stack.setHoverName(Component.translatable(splash ? "legacyconnector.splash_potion_of" : "legacyconnector.potion_of", name));
        }
        return stack;
    }

    private static final class LegacyBrewing implements IBrewingRecipe {
        @Override
        public boolean isInput(ItemStack input) {
            return valueOf(input) >= 0;
        }

        @Override
        public boolean isIngredient(ItemStack ingredient) {
            if (ingredient.isEmpty() || BuiltInRegistries.ITEM.getKey(ingredient.getItem()).getNamespace().equals("minecraft")) return false;
            return expression(ingredient) != null;
        }

        private static String expression(ItemStack ingredient) {
            if (ingredient.is(Items.PUFFERFISH)) return PotionHelper.field_151423_m;
            try {
                var view = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(ingredient);
                Item item = view == null ? null : view.getItem();
                return item != null && item.isPotionIngredient(view) ? item.getPotionEffect(view) : null;
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }

        @Override
        public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
            if (ingredient.isEmpty()) return ItemStack.EMPTY;
            boolean modIngredient = !BuiltInRegistries.ITEM.getKey(ingredient.getItem()).getNamespace().equals("minecraft");
            CompoundTag data = input.getTag();
            boolean legacyPotion = data != null && data.contains(TAG);
            if (!modIngredient && !legacyPotion) return ItemStack.EMPTY;
            int from = valueOf(input);
            String expression = expression(ingredient);
            if (from < 0 || expression == null) return ItemStack.EMPTY;
            try {
                int to = PotionHelper.applyIngredient(from, expression);
                String before = signature(from), after = signature(to);
                if (to == from || before != null && (after == null || before.equals(after))) return ItemStack.EMPTY;
                return stackOf(to);
            } catch (RuntimeException | LinkageError e) {
                LoggerFactory.getLogger("LegacyConnector/Brewing").warn("Legacy brewing failed for {} on {}: {}", ingredient, input, e.toString());
                return ItemStack.EMPTY;
            }
        }
    }
}
