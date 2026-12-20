package dev.modding.legacyconnector.core.scripts;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.crafting.AbstractIngredient;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * {@code legacyconnector:script}: a custom Forge 1.20.1 ingredient for legacy scripts (CraftTweaker / MineTweaker).
 */
public final class ScriptIngredient extends AbstractIngredient {
    public static final ResourceLocation ID = new ResourceLocation("legacyconnector", "script");
    public static final IIngredientSerializer<ScriptIngredient> SERIALIZER = new Serializer();

    private final Optional<Ingredient> base;
    private final Optional<ResourceLocation> fluid;
    private final int amount;
    private final int minDamage;
    private final int maxDamage;
    private final Optional<String> nbt;
    private final List<String> conditions;

    public ScriptIngredient(Optional<Ingredient> base, Optional<ResourceLocation> fluid, int amount, int minDamage, int maxDamage,
                            Optional<String> nbt, List<String> conditions) {
        super(displayItems(base, fluid, nbt).map(ItemValue::new));
        this.base = base;
        this.fluid = fluid;
        this.amount = amount;
        this.minDamage = minDamage;
        this.maxDamage = maxDamage;
        this.nbt = nbt;
        this.conditions = List.copyOf(conditions);
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> CraftingHelper.register(ID, SERIALIZER)));
    }

    private static Stream<ItemStack> displayItems(Optional<Ingredient> base, Optional<ResourceLocation> fluid, Optional<String> nbt) {
        if (base.isPresent()) {
            CompoundTag data = parseTag(nbt);
            return Arrays.stream(base.get().getItems()).map(s -> {
                if (data == null || data.isEmpty()) return s;
                ItemStack copy = s.copy();
                copy.getOrCreateTag().merge(data);
                return copy;
            });
        }
        Fluid f = fluid.map(BuiltInRegistries.FLUID::get).orElse(Fluids.EMPTY);
        if (f != Fluids.EMPTY && f.getBucket() != Items.AIR) return Stream.of(new ItemStack(f.getBucket()));
        return Stream.empty();
    }

    private static CompoundTag parseTag(Optional<String> nbt) {
        if (nbt.isEmpty()) return null;
        try {
            return TagParser.parseTag(nbt.get());
        } catch (CommandSyntaxException e) {
            return null;
        }
    }

    @Override
    public boolean test(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (base.isPresent() && !base.get().test(stack)) return false;
        if (fluid.isPresent()) {
            Fluid wanted = fluid.map(BuiltInRegistries.FLUID::get).orElse(Fluids.EMPTY);
            var held = FluidUtil.getFluidContained(stack);
            if (wanted == Fluids.EMPTY || held.isEmpty() || !held.get().getFluid().isSame(wanted) || held.get().getAmount() < amount) return false;
        }
        if (nbt.isPresent()) {
            CompoundTag wanted = parseTag(nbt);
            CompoundTag data = stack.getTag();
            if (wanted == null || data == null || !NbtUtils.compareNbt(wanted, data, true)) return false;
        }
        int damage = stack.isDamageableItem() ? stack.getDamageValue() : 0;
        if (minDamage >= 0 && damage < minDamage) return false;
        if (maxDamage >= 0 && damage > maxDamage) return false;
        if (!conditions.isEmpty()) {
            ScriptFunctions.Runner runner = ScriptFunctions.runner();
            if (runner != null) {
                for (String key : conditions) {
                    try {
                        if (!runner.condition(key, stack)) return false;
                    } catch (ScriptFunctions.Unknown e) {
                        // ignore unknown side conditions
                    }
                }
            }
        }
        return true;
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IIngredientSerializer<? extends Ingredient> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public JsonElement toJson() {
        JsonObject obj = new JsonObject();
        obj.addProperty("type", ID.toString());
        base.ifPresent(b -> obj.add("base", b.toJson()));
        fluid.ifPresent(f -> obj.addProperty("fluid", f.toString()));
        if (amount != 1) obj.addProperty("amount", amount);
        if (minDamage >= 0) obj.addProperty("min_damage", minDamage);
        if (maxDamage >= 0) obj.addProperty("max_damage", maxDamage);
        nbt.ifPresent(s -> obj.addProperty("nbt", s));
        if (!conditions.isEmpty()) {
            JsonArray arr = new JsonArray();
            for (String c : conditions) arr.add(c);
            obj.add("conditions", arr);
        }
        return obj;
    }

    private static final class Serializer implements IIngredientSerializer<ScriptIngredient> {
        @Override
        public ScriptIngredient parse(FriendlyByteBuf buf) {
            Optional<Ingredient> base = buf.readOptional(Ingredient::fromNetwork);
            Optional<ResourceLocation> fluid = buf.readOptional(FriendlyByteBuf::readResourceLocation);
            int amount = buf.readVarInt();
            int minDamage = buf.readVarInt();
            int maxDamage = buf.readVarInt();
            Optional<String> nbt = buf.readOptional(FriendlyByteBuf::readUtf);
            int condCount = buf.readVarInt();
            List<String> conditions = new ArrayList<>(condCount);
            for (int i = 0; i < condCount; i++) conditions.add(buf.readUtf());
            return new ScriptIngredient(base, fluid, amount, minDamage, maxDamage, nbt, conditions);
        }

        @Override
        public ScriptIngredient parse(JsonObject json) {
            Optional<Ingredient> base = json.has("base") ? Optional.of(Ingredient.fromJson(json.get("base"))) : Optional.empty();
            Optional<ResourceLocation> fluid = json.has("fluid") ? Optional.ofNullable(ResourceLocation.tryParse(GsonHelper.getAsString(json, "fluid"))) : Optional.empty();
            int amount = GsonHelper.getAsInt(json, "amount", 1);
            int minDamage = GsonHelper.getAsInt(json, "min_damage", -1);
            int maxDamage = GsonHelper.getAsInt(json, "max_damage", -1);
            Optional<String> nbt = json.has("nbt") ? Optional.of(GsonHelper.getAsString(json, "nbt")) : Optional.empty();
            List<String> conditions = new ArrayList<>();
            if (json.has("conditions") && json.get("conditions").isJsonArray()) {
                for (JsonElement el : json.getAsJsonArray("conditions")) conditions.add(el.getAsString());
            }
            return new ScriptIngredient(base, fluid, amount, minDamage, maxDamage, nbt, conditions);
        }

        @Override
        public void write(FriendlyByteBuf buf, ScriptIngredient ing) {
            buf.writeOptional(ing.base, (b, i) -> i.toNetwork(b));
            buf.writeOptional(ing.fluid, FriendlyByteBuf::writeResourceLocation);
            buf.writeVarInt(ing.amount);
            buf.writeVarInt(ing.minDamage);
            buf.writeVarInt(ing.maxDamage);
            buf.writeOptional(ing.nbt, FriendlyByteBuf::writeUtf);
            buf.writeVarInt(ing.conditions.size());
            for (String c : ing.conditions) buf.writeUtf(c);
        }
    }
}
