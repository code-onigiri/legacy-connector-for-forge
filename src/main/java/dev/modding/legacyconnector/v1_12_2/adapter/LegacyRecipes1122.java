package dev.modding.legacyconnector.v1_12_2.adapter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.modding.legacyconnector.v1_12_2.bridge.Registries1122;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;
import dev.modding.legacyconnector.v1_12_2.bridge.WorldBridge1122;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import legacyconnector.v1_12_2.net.minecraft.inventory.Container;
import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.IRecipe;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.crafting.AbstractIngredient;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * 1.12.2 crafting recipes that a data pack recipe alone cannot express (Forge 1.20.1).
 */
public final class LegacyRecipes1122 {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Recipes");
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "legacyconnector");
    private static final RegistryObject<RecipeSerializer<Shaped>> SHAPED = SERIALIZERS.register("legacy_shaped_1122", ShapedSerializer::new);
    private static final RegistryObject<RecipeSerializer<Shapeless>> SHAPELESS = SERIALIZERS.register("legacy_shapeless_1122", ShapelessSerializer::new);
    private static final RegistryObject<RecipeSerializer<Custom>> CUSTOM = SERIALIZERS.register("legacy_custom_1122", CustomSerializer::new);

    private static int failures;

    private LegacyRecipes1122() {}

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
        modBus.addListener((RegisterEvent e) -> {
            if (e.getRegistryKey().equals(Registries.RECIPE_SERIALIZER)) {
                CraftingHelper.register(new ResourceLocation("legacyconnector", "legacy_stacks"), ShownStacks.SERIALIZER);
            }
        });
    }

    public static String shapedType() {
        return "legacyconnector:legacy_shaped_1122";
    }

    public static String shapelessType() {
        return "legacyconnector:legacy_shapeless_1122";
    }

    public static String customType() {
        return "legacyconnector:legacy_custom_1122";
    }

    public static boolean overridesLogic(IRecipe recipe) {
        for (Class<?> c = recipe.getClass(); c != null && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
            try {
                for (var m : c.getDeclaredMethods()) {
                    if (m.isBridge() || java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
                    if (m.getName().equals("getCraftingResult") && m.getParameterCount() == 1
                            || m.getName().equals("matches") && m.getParameterCount() == 2) return true;
                }
            } catch (LinkageError e) {
                return false;
            }
        }
        return false;
    }

    private static final Map<String, IRecipe> BY_NAME = new ConcurrentHashMap<>();

    private static IRecipe legacy(String id) {
        IRecipe known = BY_NAME.get(id);
        if (known != null && Registries1122.RECIPES.containsValue(known)) return known;
        BY_NAME.clear();
        for (var e : Registries1122.RECIPES.getEntries()) {
            if (e.getKey() != null) BY_NAME.put(e.getKey().toString(), e.getValue());
        }
        return BY_NAME.get(id);
    }

    private static InventoryCrafting grid(CraftingContainer input) {
        return grid(input, Math.max(3, input.getWidth()), Math.max(3, input.getHeight()));
    }

    public static InventoryCrafting craftMatrix(CraftingContainer input) {
        return grid(input, input.getWidth(), input.getHeight());
    }

    private static InventoryCrafting grid(CraftingContainer input, int width, int height) {
        InventoryCrafting grid = width == 3 && height == 3 && input instanceof TransientCraftingContainer nativeGrid
                && nativeGrid.menu instanceof dev.modding.legacyconnector.v1_12_2.bridge.Crafting1122.Workbench table
                ? table.legacyconnector$workbenchGrid() : null;
        if (grid == null) grid = new InventoryCrafting((Container) null, width, height);
        grid.mcc$read(input);
        return grid;
    }

    private static void failed(String name, Throwable e) {
        if (failures++ < 5 || failures % 500 == 0) LOG.warn("The 1.12.2 recipe {} failed ({} so far): {}", name, failures, e.toString());
    }

    private static final Map<String, Map<Item, Item>> SUBSTITUTED = new ConcurrentHashMap<>();
    private static final int MAX_SUBSTITUTIONS = 64;

    private static boolean matches(String name, CraftingContainer input, Level level) {
        if (matchesAsIs(name, input, level)) {
            SUBSTITUTED.remove(name);
            return true;
        }
        if (input.isEmpty() || !dev.modding.legacyconnector.api.internal.RecipeRewrites.anyGroup()) return false;
        List<Item> grouped = new ArrayList<>();
        List<List<Item>> choices = new ArrayList<>();
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack st = input.getItem(i);
            if (st.isEmpty() || grouped.contains(st.getItem())) continue;
            var others = dev.modding.legacyconnector.api.internal.RecipeRewrites.sameAs(st.getItem());
            if (others.isEmpty()) continue;
            grouped.add(st.getItem());
            List<Item> options = new ArrayList<>();
            options.add(st.getItem());
            options.addAll(others);
            choices.add(options);
        }
        if (grouped.isEmpty()) return false;
        int[] pick = new int[grouped.size()];
        for (int tried = 0; tried < MAX_SUBSTITUTIONS; tried++) {
            int k = 0;
            while (k < pick.length && ++pick[k] == choices.get(k).size()) pick[k++] = 0;
            if (k == pick.length) return false;
            Map<Item, Item> subst = new HashMap<>();
            for (int i = 0; i < pick.length; i++) if (pick[i] != 0) subst.put(grouped.get(i), choices.get(i).get(pick[i]));
            if (matchesAsIs(name, substitute(input, subst), level)) {
                SUBSTITUTED.put(name, Map.copyOf(subst));
                return true;
            }
        }
        return false;
    }

    private static CraftingContainer substitute(CraftingContainer input, Map<Item, Item> subst) {
        if (subst == null || subst.isEmpty()) return input;
        var menu = input instanceof TransientCraftingContainer original ? original.menu : new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        };
        TransientCraftingContainer copy = new TransientCraftingContainer(menu, input.getWidth(), input.getHeight());
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack s = input.getItem(i);
            Item to = s.isEmpty() ? null : subst.get(s.getItem());
            if (to == null) {
                copy.items.set(i, s);
            } else {
                ItemStack replaced = new ItemStack(to, s.getCount());
                if (s.hasTag()) replaced.setTag(s.getTag().copy());
                copy.items.set(i, replaced);
            }
        }
        return copy;
    }

    private static boolean matchesAsIs(String name, CraftingContainer input, Level level) {
        IRecipe r = legacy(name);
        if (r == null || input.isEmpty()) return false;
        try {
            var world = WorldBridge1122.wrap(level);
            InventoryCrafting grid = grid(input);
            if (!r.matches(grid, world)) return false;
            var out = r.getCraftingResult(grid);
            return out != null && !out.isEmpty();
        } catch (RuntimeException | LinkageError e) {
            failed(name, e);
            return false;
        }
    }

    private static ItemStack assemble(String name, CraftingContainer input) {
        IRecipe r = legacy(name);
        if (r == null) return ItemStack.EMPTY;
        try {
            var out = r.getCraftingResult(grid(substitute(input, SUBSTITUTED.get(name))));
            return out == null ? ItemStack.EMPTY : dev.modding.legacyconnector.api.internal.RecipeRewrites.swapped(Stacks1122.toModern(out).copy());
        } catch (RuntimeException | LinkageError e) {
            failed(name, e);
            return ItemStack.EMPTY;
        }
    }

    private static final class Shaped extends ShapedRecipe {
        private final ShapedRecipe delegate;
        private final String name;

        Shaped(ShapedRecipe delegate, String name) {
            super(delegate.getId(), delegate.getGroup(), delegate.category(),
                    delegate.getWidth(), delegate.getHeight(), delegate.getIngredients(),
                    delegate.getResultItem(null), delegate.showNotification());
            this.delegate = delegate;
            this.name = name;
        }

        @Override
        public boolean matches(CraftingContainer input, Level level) {
            return LegacyRecipes1122.matches(name, input, level);
        }

        @Override
        public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
            return LegacyRecipes1122.assemble(name, input);
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return SHAPED.get();
        }
    }

    private static final class Shapeless extends ShapelessRecipe {
        private final ShapelessRecipe delegate;
        private final String name;

        Shapeless(ShapelessRecipe delegate, String name) {
            super(delegate.getId(), delegate.getGroup(), delegate.category(),
                    delegate.getResultItem(null), delegate.getIngredients());
            this.delegate = delegate;
            this.name = name;
        }

        @Override
        public boolean matches(CraftingContainer input, Level level) {
            return LegacyRecipes1122.matches(name, input, level);
        }

        @Override
        public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
            return LegacyRecipes1122.assemble(name, input);
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return SHAPELESS.get();
        }
    }

    private static final class Custom extends CustomRecipe {
        private final String name;
        private volatile NonNullList<Ingredient> ingredients;

        Custom(ResourceLocation id, String name) {
            super(id, CraftingBookCategory.MISC);
            this.name = name;
        }

        @Override
        public boolean matches(CraftingContainer input, Level level) {
            return LegacyRecipes1122.matches(name, input, level);
        }

        @Override
        public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
            return LegacyRecipes1122.assemble(name, input);
        }

        @Override
        public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
            IRecipe r = legacy(name);
            if (r == null) return super.getRemainingItems(input);
            try {
                InventoryCrafting grid = grid(substitute(input, SUBSTITUTED.get(name)));
                var left = r.getRemainingItems(grid);
                NonNullList<ItemStack> out = NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
                for (int y = 0; y < input.getHeight(); y++) {
                    for (int x = 0; x < input.getWidth(); x++) {
                        int slot = x + y * grid.getWidth();
                        if (left != null && slot < left.size()) out.set(x + y * input.getWidth(), Stacks1122.toModern(left.get(slot)).copy());
                    }
                }
                return out;
            } catch (RuntimeException | LinkageError e) {
                failed(name, e);
                return super.getRemainingItems(input);
            }
        }

        @Override
        public NonNullList<Ingredient> getIngredients() {
            NonNullList<Ingredient> list = ingredients;
            if (list != null) return list;
            list = NonNullList.create();
            IRecipe r = legacy(name);
            try {
                if (r != null) {
                    for (var in : r.getIngredients()) {
                        if (in == null) continue;
                        List<ItemStack> shown = new ArrayList<>();
                        for (var stack : in.getMatchingStacks()) {
                            ItemStack modern = Stacks1122.toModern(stack);
                            if (!modern.isEmpty()) shown.add(modern.copy());
                        }
                        if (!shown.isEmpty()) list.add(ShownStacks.of(shown));
                    }
                }
            } catch (RuntimeException | LinkageError e) {
                failed(name, e);
            }
            ingredients = list;
            return list;
        }

        @Override
        public ItemStack getResultItem(RegistryAccess registries) {
            IRecipe r = legacy(name);
            if (r == null) return ItemStack.EMPTY;
            try {
                var out = r.getRecipeOutput();
                return out == null ? ItemStack.EMPTY : Stacks1122.toModern(out).copy();
            } catch (RuntimeException | LinkageError e) {
                failed(name, e);
                return ItemStack.EMPTY;
            }
        }

        @Override
        public boolean canCraftInDimensions(int width, int height) {
            IRecipe r = legacy(name);
            if (r == null) return true;
            try {
                return r.canFit(width, height);
            } catch (RuntimeException | LinkageError e) {
                failed(name, e);
                return true;
            }
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return CUSTOM.get();
        }
    }

    private static final class CustomSerializer implements RecipeSerializer<Custom> {
        @Override
        public Custom fromJson(ResourceLocation id, JsonObject json) {
            return new Custom(id, GsonHelper.getAsString(json, "legacy"));
        }

        @Override
        public Custom fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new Custom(id, buf.readUtf());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, Custom recipe) {
            buf.writeUtf(recipe.name);
        }
    }

    private static final class ShapedSerializer implements RecipeSerializer<Shaped> {
        @Override
        public Shaped fromJson(ResourceLocation id, JsonObject json) {
            ShapedRecipe delegate = RecipeSerializer.SHAPED_RECIPE.fromJson(id, json);
            String legacyName = GsonHelper.getAsString(json, "legacy");
            return new Shaped(delegate, legacyName);
        }

        @Override
        public Shaped fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ShapedRecipe delegate = RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf);
            String legacyName = buf.readUtf();
            return new Shaped(delegate, legacyName);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, Shaped recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, recipe.delegate);
            buf.writeUtf(recipe.name);
        }
    }

    private static final class ShapelessSerializer implements RecipeSerializer<Shapeless> {
        @Override
        public Shapeless fromJson(ResourceLocation id, JsonObject json) {
            ShapelessRecipe delegate = RecipeSerializer.SHAPELESS_RECIPE.fromJson(id, json);
            String legacyName = GsonHelper.getAsString(json, "legacy");
            return new Shapeless(delegate, legacyName);
        }

        @Override
        public Shapeless fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ShapelessRecipe delegate = RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id, buf);
            String legacyName = buf.readUtf();
            return new Shapeless(delegate, legacyName);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, Shapeless recipe) {
            RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buf, recipe.delegate);
            buf.writeUtf(recipe.name);
        }
    }

    /** Matches by item (ignoring NBT), displays the registered stacks with their NBT. */
    public static final class ShownStacks extends AbstractIngredient {
        private final List<ItemStack> stacks;

        public ShownStacks(List<ItemStack> stacks) {
            super(Stream.of(new ItemListValue(stacks)));
            this.stacks = List.copyOf(stacks);
        }

        public static Ingredient of(List<ItemStack> stacks) {
            return new ShownStacks(stacks);
        }

        @Override
        public boolean test(@Nullable ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            for (ItemStack s : stacks) {
                if (stack.is(s.getItem())) return true;
            }
            return false;
        }

        @Override
        public boolean isSimple() {
            return true;
        }

        @Override
        public IIngredientSerializer<? extends Ingredient> getSerializer() {
            return SERIALIZER;
        }

        @Override
        public JsonElement toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("type", "legacyconnector:legacy_stacks");
            JsonArray arr = new JsonArray();
            for (ItemStack s : stacks) {
                JsonObject item = new JsonObject();
                ResourceLocation key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem());
                item.addProperty("item", key.toString());
                if (s.getCount() != 1) item.addProperty("count", s.getCount());
                if (s.hasTag()) item.addProperty("nbt", s.getTag().toString());
                arr.add(item);
            }
            obj.add("stacks", arr);
            return obj;
        }

        private record ItemListValue(List<ItemStack> stacks) implements Value {
            @Override
            public java.util.Collection<ItemStack> getItems() {
                return stacks;
            }

            @Override
            public JsonObject serialize() {
                return new JsonObject();
            }
        }

        public static final IIngredientSerializer<ShownStacks> SERIALIZER = new IIngredientSerializer<>() {
            @Override
            public ShownStacks parse(FriendlyByteBuf buffer) {
                int count = buffer.readVarInt();
                List<ItemStack> list = new ArrayList<>(count);
                for (int i = 0; i < count; i++) list.add(buffer.readItem());
                return new ShownStacks(list);
            }

            @Override
            public ShownStacks parse(JsonObject json) {
                List<ItemStack> list = new ArrayList<>();
                JsonArray arr = GsonHelper.getAsJsonArray(json, "stacks");
                for (JsonElement e : arr) {
                    if (e.isJsonObject()) list.add(CraftingHelper.getItemStack(e.getAsJsonObject(), true, true));
                }
                return new ShownStacks(list);
            }

            @Override
            public void write(FriendlyByteBuf buffer, ShownStacks ingredient) {
                buffer.writeVarInt(ingredient.stacks.size());
                for (ItemStack s : ingredient.stacks) buffer.writeItem(s);
            }
        };
    }
}
