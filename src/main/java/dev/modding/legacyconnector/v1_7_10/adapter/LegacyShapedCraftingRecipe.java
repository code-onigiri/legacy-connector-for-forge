package dev.modding.legacyconnector.v1_7_10.adapter;

import com.google.gson.JsonObject;
import dev.modding.legacyconnector.v1_7_10.bridge.RecipeBridge;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.IRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

/**
 * A shaped legacy 1.7.10 recipe subclass with custom matching or result logic.
 */
public final class LegacyShapedCraftingRecipe extends ShapedRecipe {
    public static final RegistryObject<RecipeSerializer<LegacyShapedCraftingRecipe>> SERIALIZER =
            LegacyCraftingRecipe.REGISTER.register("legacy_shaped_recipe", Serializer::new);

    private final ShapedRecipe delegate;
    private final int index;

    public LegacyShapedCraftingRecipe(ShapedRecipe delegate, int index) {
        super(delegate.getId(), delegate.getGroup(), delegate.category(),
                delegate.getWidth(), delegate.getHeight(), delegate.getIngredients(),
                delegate.getResultItem(null), delegate.showNotification());
        this.delegate = delegate;
        this.index = index;
    }

    private IRecipe legacy() {
        return RecipeBridge.custom(index);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return LegacyCraftingRecipe.matches(legacy(), input, level);
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        return LegacyCraftingRecipe.assemble(legacy(), input);
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return delegate.getResultItem(registries);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }

    private static final class Serializer implements RecipeSerializer<LegacyShapedCraftingRecipe> {
        @Override
        public LegacyShapedCraftingRecipe fromJson(ResourceLocation id, JsonObject json) {
            ShapedRecipe delegate = RecipeSerializer.SHAPED_RECIPE.fromJson(id, json);
            int index = GsonHelper.getAsInt(json, "index");
            return new LegacyShapedCraftingRecipe(delegate, index);
        }

        @Override
        public LegacyShapedCraftingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ShapedRecipe delegate = RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf);
            int index = buf.readVarInt();
            return new LegacyShapedCraftingRecipe(delegate, index);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, LegacyShapedCraftingRecipe recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, recipe.delegate);
            buf.writeVarInt(recipe.index);
        }
    }
}
