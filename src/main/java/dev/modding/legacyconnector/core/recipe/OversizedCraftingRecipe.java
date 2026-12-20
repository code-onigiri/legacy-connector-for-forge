package dev.modding.legacyconnector.core.recipe;

import com.google.gson.JsonObject;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * Legacy crafting may produce more items than one inventory slot can hold.
 * Carries the output count separately from the standard recipe JSON serializer on Forge 1.20.1.
 */
public final class OversizedCraftingRecipe {
    public static final DeferredRegister<RecipeSerializer<?>> REGISTER = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "legacyconnector");

    public static final RegistryObject<RecipeSerializer<Shaped>> SHAPED = REGISTER.register("oversized_shaped", () -> new RecipeSerializer<>() {
        @Override
        public Shaped fromJson(ResourceLocation id, JsonObject json) {
            ShapedRecipe delegate = RecipeSerializer.SHAPED_RECIPE.fromJson(id, GsonHelper.getAsJsonObject(json, "recipe"));
            int count = positive(GsonHelper.getAsInt(json, "count"));
            return new Shaped(delegate, count);
        }

        @Override
        public Shaped fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ShapedRecipe delegate = RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf);
            int count = positive(buf.readVarInt());
            return new Shaped(delegate, count);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, Shaped recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, recipe.delegate);
            buf.writeVarInt(recipe.count);
        }
    });

    public static final RegistryObject<RecipeSerializer<Shapeless>> SHAPELESS = REGISTER.register("oversized_shapeless", () -> new RecipeSerializer<>() {
        @Override
        public Shapeless fromJson(ResourceLocation id, JsonObject json) {
            ShapelessRecipe delegate = RecipeSerializer.SHAPELESS_RECIPE.fromJson(id, GsonHelper.getAsJsonObject(json, "recipe"));
            int count = positive(GsonHelper.getAsInt(json, "count"));
            return new Shapeless(delegate, count);
        }

        @Override
        public Shapeless fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ShapelessRecipe delegate = RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id, buf);
            int count = positive(buf.readVarInt());
            return new Shapeless(delegate, count);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, Shapeless recipe) {
            RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buf, recipe.delegate);
            buf.writeVarInt(recipe.count);
        }
    });

    private OversizedCraftingRecipe() {}

    private static int positive(int count) {
        if (count < 1) throw new IllegalArgumentException("Crafting output count must be positive");
        return count;
    }

    public static final class Shaped extends ShapedRecipe {
        private final ShapedRecipe delegate;
        private final int count;

        public Shaped(ShapedRecipe delegate, int count) {
            super(delegate.getId(), delegate.getGroup(), delegate.category(),
                    delegate.getWidth(), delegate.getHeight(), delegate.getIngredients(),
                    delegate.getResultItem(null).copyWithCount(positive(count)), delegate.showNotification());
            this.delegate = delegate;
            this.count = count;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return SHAPED.get();
        }
    }

    public static final class Shapeless extends ShapelessRecipe {
        private final ShapelessRecipe delegate;
        private final int count;

        public Shapeless(ShapelessRecipe delegate, int count) {
            super(delegate.getId(), delegate.getGroup(), delegate.category(),
                    delegate.getResultItem(null).copyWithCount(positive(count)), delegate.getIngredients());
            this.delegate = delegate;
            this.count = count;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return SHAPELESS.get();
        }
    }
}
