package dev.modding.legacyconnector.v1_7_10.adapter;

import com.google.gson.JsonObject;
import dev.modding.legacyconnector.v1_7_10.bridge.RecipeBridge;
import java.util.concurrent.atomic.AtomicInteger;
import legacyconnector.v1_7_10.net.minecraft.inventory.ContainerWorkbench;
import legacyconnector.v1_7_10.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.IRecipe;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * A crafting recipe that is a custom legacy 1.7.10 {@link IRecipe}: the data pack names it by index,
 * and matching/result come from the legacy object.
 */
public final class LegacyCraftingRecipe implements CraftingRecipe {
    public static final DeferredRegister<RecipeSerializer<?>> REGISTER = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "legacyconnector");
    public static final RegistryObject<RecipeSerializer<LegacyCraftingRecipe>> SERIALIZER = REGISTER.register("legacy_recipe", Serializer::new);
    private static final AtomicInteger FAILURES = new AtomicInteger();

    private final ResourceLocation id;
    private final int index;
    private volatile NonNullList<Ingredient> ingredients;

    public LegacyCraftingRecipe(ResourceLocation id, int index) {
        this.id = id;
        this.index = index;
    }

    private IRecipe legacy() {
        return RecipeBridge.custom(index);
    }

    static InventoryCrafting view(CraftingContainer input) {
        return new InventoryCrafting(input);
    }

    static void failed(Throwable e) {
        if (FAILURES.incrementAndGet() <= 5) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Recipes").warn("A custom legacy recipe failed: {}", e.toString());
        }
    }

    private static boolean workbench(CraftingContainer input) {
        return input instanceof TransientCraftingContainer grid && grid.menu instanceof CraftingMenu;
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return matches(legacy(), input, level);
    }

    static boolean matches(IRecipe r, CraftingContainer input, Level level) {
        if (r == null || input.isEmpty()) return false;
        try {
            InventoryCrafting grid = view(input);
            World world = World.mcc$wrap(level);
            return workbench(input) ? ContainerWorkbench.mcc$matches(r, grid, world) : r.matches(grid, world);
        } catch (RuntimeException | LinkageError e) {
            failed(e);
            return false;
        }
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        return assemble(legacy(), input);
    }

    static ItemStack assemble(IRecipe r, CraftingContainer input) {
        if (r == null) return ItemStack.EMPTY;
        try {
            InventoryCrafting grid = view(input);
            var out = workbench(input) ? ContainerWorkbench.mcc$assemble(r, grid) : r.getCraftingResult(grid);
            return out == null ? ItemStack.EMPTY : legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$toModern(out).copy();
        } catch (RuntimeException | LinkageError e) {
            failed(e);
            return ItemStack.EMPTY;
        }
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        NonNullList<ItemStack> left = CraftingRecipe.super.getRemainingItems(input);
        if (!(legacy() instanceof LegacyRecipeRemainder r)) return left;
        try {
            var extra = r.mcc$remainingItems(view(input));
            if (extra == null) return left;
            for (int i = 0; i < Math.min(extra.length, left.size()); i++) {
                if (extra[i] == null) continue;
                ItemStack modern = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$toModern(extra[i]);
                if (!modern.isEmpty()) left.set(i, modern.copy());
            }
        } catch (RuntimeException | LinkageError e) {
            failed(e);
        }
        return left;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        IRecipe r = legacy();
        try {
            var out = r == null ? null : r.getRecipeOutput();
            return out == null ? ItemStack.EMPTY : legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$toModern(out).copy();
        } catch (RuntimeException | LinkageError e) {
            failed(e);
            return ItemStack.EMPTY;
        }
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = ingredients;
        if (list == null) ingredients = list = LegacyRecipeInputs.of(legacy());
        return list;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.MISC;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }

    private static final class Serializer implements RecipeSerializer<LegacyCraftingRecipe> {
        @Override
        public LegacyCraftingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new LegacyCraftingRecipe(id, GsonHelper.getAsInt(json, "index"));
        }

        @Override
        public LegacyCraftingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new LegacyCraftingRecipe(id, buf.readVarInt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, LegacyCraftingRecipe recipe) {
            buf.writeVarInt(recipe.index);
        }
    }
}
