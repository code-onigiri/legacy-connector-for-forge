package dev.modding.legacyconnector.core.scripts;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * Forge 1.20.1 crafting recipes for legacy scripts ({@code legacyconnector:script_shaped} and {@code script_shapeless})
 * supporting remainder rules (keep/damage/replace/function) and recipe functions/actions.
 */
public final class ScriptCraftingRecipe {
    private ScriptCraftingRecipe() {}

    public record Rule(Ingredient ingredient, String kind, int damage, ItemStack item, String function) {
        public Rule(Ingredient ingredient, String kind, int damage, ItemStack item) {
            this(ingredient, kind, damage, item, "");
        }

        public ItemStack remainder(ItemStack stack) {
            return switch (kind) {
                case "keep" -> stack.copyWithCount(1);
                case "damage" -> {
                    ItemStack copy = stack.copyWithCount(1);
                    if (!copy.isDamageableItem()) yield copy;
                    int damaged = copy.getDamageValue() + Math.max(1, damage);
                    if (damaged >= copy.getMaxDamage()) yield ItemStack.EMPTY;
                    copy.setDamageValue(damaged);
                    yield copy;
                }
                case "replace" -> item.copy();
                case "function" -> {
                    ScriptFunctions.Runner runner = ScriptFunctions.runner();
                    if (runner == null) yield null;
                    try {
                        ItemStack out = runner.transform(function, stack.copyWithCount(1), ForgeHooks.getCraftingPlayer());
                        yield out == null ? ItemStack.EMPTY : out;
                    } catch (ScriptFunctions.Unknown e) {
                        yield null;
                    }
                }
                default -> ItemStack.EMPTY;
            };
        }

        static Rule fromJson(JsonObject obj) {
            Ingredient ing = Ingredient.fromJson(obj.get("ingredient"));
            String kind = GsonHelper.getAsString(obj, "kind", "none");
            int dmg = GsonHelper.getAsInt(obj, "damage", 1);
            ItemStack item = obj.has("item") && obj.get("item").isJsonObject()
                    ? CraftingHelper.getItemStack(obj.getAsJsonObject("item"), true, true)
                    : ItemStack.EMPTY;
            String fn = GsonHelper.getAsString(obj, "function", "");
            return new Rule(ing, kind, dmg, item, fn);
        }

        static Rule fromNetwork(FriendlyByteBuf buf) {
            return new Rule(Ingredient.fromNetwork(buf), buf.readUtf(), buf.readVarInt(), buf.readItem(), buf.readUtf());
        }

        void toNetwork(FriendlyByteBuf buf) {
            ingredient.toNetwork(buf);
            buf.writeUtf(kind);
            buf.writeVarInt(damage);
            buf.writeItem(item);
            buf.writeUtf(function);
        }
    }

    public record Functions(String function, String action, Map<String, Integer> marks) {
        public static final Functions NONE = new Functions("", "", Map.of());

        static Functions fromJson(JsonObject obj) {
            String fn = GsonHelper.getAsString(obj, "function", "");
            String act = GsonHelper.getAsString(obj, "action", "");
            Map<String, Integer> marks = new HashMap<>();
            if (obj.has("marks") && obj.get("marks").isJsonObject()) {
                for (var e : obj.getAsJsonObject("marks").entrySet()) {
                    marks.put(e.getKey(), e.getValue().getAsInt());
                }
            }
            return new Functions(fn, act, marks);
        }

        static Functions fromNetwork(FriendlyByteBuf buf) {
            String fn = buf.readUtf();
            String act = buf.readUtf();
            int n = buf.readVarInt();
            Map<String, Integer> marks = new HashMap<>(n);
            for (int i = 0; i < n; i++) marks.put(buf.readUtf(), buf.readVarInt());
            return new Functions(fn, act, marks);
        }

        void toNetwork(FriendlyByteBuf buf) {
            buf.writeUtf(function);
            buf.writeUtf(action);
            buf.writeVarInt(marks.size());
            for (var e : marks.entrySet()) {
                buf.writeUtf(e.getKey());
                buf.writeVarInt(e.getValue());
            }
        }

        ItemStack result(ItemStack result, Map<String, ItemStack> marked) {
            if (function.isEmpty()) return result;
            ScriptFunctions.Runner runner = ScriptFunctions.runner();
            if (runner == null) return result;
            try {
                ItemStack out = runner.recipe(function, result.copy(), marked, ForgeHooks.getCraftingPlayer());
                return out == null ? ItemStack.EMPTY : out;
            } catch (ScriptFunctions.Unknown e) {
                return result;
            }
        }
    }

    static List<Rule> rulesFromJson(JsonObject json) {
        List<Rule> out = new ArrayList<>();
        if (json.has("remainders") && json.get("remainders").isJsonArray()) {
            JsonArray arr = json.getAsJsonArray("remainders");
            for (JsonElement el : arr) {
                if (el.isJsonObject()) out.add(Rule.fromJson(el.getAsJsonObject()));
            }
        }
        return out;
    }

    static Map<String, ItemStack> markedShaped(ShapedRecipe recipe, Map<String, Integer> marks, CraftingContainer input) {
        Map<String, ItemStack> out = new HashMap<>();
        if (marks.isEmpty()) return out;
        int w = recipe.getWidth();
        int h = recipe.getHeight();
        List<Ingredient> ingredients = recipe.getIngredients();
        int cw = input.getWidth();
        int ch = input.getHeight();
        for (int ox = 0; ox <= cw - w; ox++) {
            for (int oy = 0; oy <= ch - h; oy++) {
                for (boolean mirror : new boolean[] {false, true}) {
                    boolean ok = true;
                    for (int y = 0; ok && y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            int gx = ox + (mirror ? w - 1 - x : x);
                            int gy = oy + y;
                            if (!ingredients.get(x + y * w).test(input.getItem(gx + gy * cw))) {
                                ok = false;
                                break;
                            }
                        }
                    }
                    if (ok) {
                        for (var m : marks.entrySet()) {
                            int index = m.getValue();
                            if (index < 0 || index >= w * h) continue;
                            int x = index % w;
                            int y = index / w;
                            int gx = ox + (mirror ? w - 1 - x : x);
                            int gy = oy + y;
                            out.put(m.getKey(), input.getItem(gx + gy * cw).copy());
                        }
                        return out;
                    }
                }
            }
        }
        return out;
    }

    static Map<String, ItemStack> markedShapeless(List<Ingredient> ingredients, Map<String, Integer> marks, CraftingContainer input) {
        Map<String, ItemStack> out = new HashMap<>();
        if (marks.isEmpty()) return out;
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < input.getContainerSize(); i++) {
            if (!input.getItem(i).isEmpty()) stacks.add(input.getItem(i));
        }
        boolean[] used = new boolean[stacks.size()];
        ItemStack[] byIngredient = new ItemStack[ingredients.size()];
        for (int k = 0; k < ingredients.size(); k++) {
            for (int s = 0; s < stacks.size(); s++) {
                if (!used[s] && ingredients.get(k).test(stacks.get(s))) {
                    used[s] = true;
                    byIngredient[k] = stacks.get(s);
                    break;
                }
            }
        }
        for (var m : marks.entrySet()) {
            int index = m.getValue();
            if (index >= 0 && index < byIngredient.length && byIngredient[index] != null) {
                out.put(m.getKey(), byIngredient[index].copy());
            }
        }
        return out;
    }

    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !(event.getInventory() instanceof CraftingContainer grid)) return;
        var recipe = player.level().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, player.level());
        if (recipe.isEmpty()) return;
        Functions f = recipe.get() instanceof Shaped s ? s.functions : recipe.get() instanceof Shapeless s ? s.functions : null;
        if (f == null || f.action().isEmpty()) return;
        ScriptFunctions.Runner runner = ScriptFunctions.runner();
        if (runner == null) return;
        try {
            runner.action(f.action(), event.getCrafting().copy(), player);
        } catch (ScriptFunctions.Unknown e) {
            // logged by runner
        }
    }

    public static NonNullList<ItemStack> apply(List<Rule> rules, CraftingContainer input, NonNullList<ItemStack> remainders) {
        for (int slot = 0; slot < input.getContainerSize() && slot < remainders.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) continue;
            for (Rule rule : rules) {
                if (rule.ingredient().test(stack)) {
                    ItemStack r = rule.remainder(stack);
                    if (r != null) remainders.set(slot, r);
                    break;
                }
            }
        }
        return remainders;
    }

    public static final DeferredRegister<RecipeSerializer<?>> REGISTER = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "legacyconnector");

    public static final RegistryObject<RecipeSerializer<Shaped>> SHAPED = REGISTER.register("script_shaped", ShapedSerializer::new);
    public static final RegistryObject<RecipeSerializer<Shapeless>> SHAPELESS = REGISTER.register("script_shapeless", ShapelessSerializer::new);

    public static void register(IEventBus modBus) {
        REGISTER.register(modBus);
        ScriptIngredient.register(modBus);
        ScriptLootModifier.REGISTER.register(modBus);
        MinecraftForge.EVENT_BUS.addListener(ScriptCraftingRecipe::onItemCrafted);
    }

    private static final class ShapedSerializer implements RecipeSerializer<Shaped> {
        @Override
        public Shaped fromJson(ResourceLocation id, JsonObject json) {
            ShapedRecipe delegate = RecipeSerializer.SHAPED_RECIPE.fromJson(id, json);
            return new Shaped(delegate, rulesFromJson(json), Functions.fromJson(json));
        }

        @Override
        public Shaped fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ShapedRecipe delegate = RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf);
            int n = buf.readVarInt();
            List<Rule> rules = new ArrayList<>(n);
            for (int i = 0; i < n; i++) rules.add(Rule.fromNetwork(buf));
            return new Shaped(delegate, rules, Functions.fromNetwork(buf));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, Shaped recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, recipe.delegate);
            buf.writeVarInt(recipe.rules.size());
            for (Rule r : recipe.rules) r.toNetwork(buf);
            recipe.functions.toNetwork(buf);
        }
    }

    private static final class ShapelessSerializer implements RecipeSerializer<Shapeless> {
        @Override
        public Shapeless fromJson(ResourceLocation id, JsonObject json) {
            ShapelessRecipe delegate = RecipeSerializer.SHAPELESS_RECIPE.fromJson(id, json);
            return new Shapeless(delegate, rulesFromJson(json), Functions.fromJson(json));
        }

        @Override
        public Shapeless fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ShapelessRecipe delegate = RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id, buf);
            int n = buf.readVarInt();
            List<Rule> rules = new ArrayList<>(n);
            for (int i = 0; i < n; i++) rules.add(Rule.fromNetwork(buf));
            return new Shapeless(delegate, rules, Functions.fromNetwork(buf));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, Shapeless recipe) {
            RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buf, recipe.delegate);
            buf.writeVarInt(recipe.rules.size());
            for (Rule r : recipe.rules) r.toNetwork(buf);
            recipe.functions.toNetwork(buf);
        }
    }

    public static final class Shaped extends ShapedRecipe {
        private final ShapedRecipe delegate;
        private final List<Rule> rules;
        private final Functions functions;

        public Shaped(ShapedRecipe delegate, List<Rule> rules) {
            this(delegate, rules, Functions.NONE);
        }

        public Shaped(ShapedRecipe delegate, List<Rule> rules, Functions functions) {
            super(delegate.getId(), delegate.getGroup(), delegate.category(), delegate.getWidth(), delegate.getHeight(),
                    delegate.getIngredients(), delegate.getResultItem(RegistryAccess.EMPTY), delegate.showNotification());
            this.delegate = delegate;
            this.rules = List.copyOf(rules);
            this.functions = functions;
        }

        public List<Rule> rules() {
            return rules;
        }

        public Functions functions() {
            return functions;
        }

        @Override
        public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
            ItemStack result = super.assemble(input, registries);
            if (functions.function().isEmpty()) return result;
            return functions.result(result, markedShaped(this, functions.marks(), input));
        }

        @Override
        public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
            return apply(rules, input, super.getRemainingItems(input));
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return SHAPED.get();
        }
    }

    public static final class Shapeless extends ShapelessRecipe {
        private final ShapelessRecipe delegate;
        private final List<Rule> rules;
        private final Functions functions;

        public Shapeless(ShapelessRecipe delegate, List<Rule> rules) {
            this(delegate, rules, Functions.NONE);
        }

        public Shapeless(ShapelessRecipe delegate, List<Rule> rules, Functions functions) {
            super(delegate.getId(), delegate.getGroup(), delegate.category(),
                    delegate.getResultItem(RegistryAccess.EMPTY), delegate.getIngredients());
            this.delegate = delegate;
            this.rules = List.copyOf(rules);
            this.functions = functions;
        }

        public List<Rule> rules() {
            return rules;
        }

        public Functions functions() {
            return functions;
        }

        @Override
        public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
            ItemStack result = super.assemble(input, registries);
            if (functions.function().isEmpty()) return result;
            return functions.result(result, markedShapeless(getIngredients(), functions.marks(), input));
        }

        @Override
        public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
            return apply(rules, input, super.getRemainingItems(input));
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return SHAPELESS.get();
        }
    }
}
