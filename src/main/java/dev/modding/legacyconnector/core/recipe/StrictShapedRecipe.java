package dev.modding.legacyconnector.core.recipe;

import com.google.gson.JsonObject;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Vanilla shaped-recipe data and behavior on 1.20.1, matching the authored orientation only (no mirroring). */
public final class StrictShapedRecipe extends ShapedRecipe {
    public static final DeferredRegister<RecipeSerializer<?>> REGISTER = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "legacyconnector");

    public static final RegistryObject<RecipeSerializer<StrictShapedRecipe>> SERIALIZER =
            REGISTER.register("strict_shaped", () -> new RecipeSerializer<>() {
                @Override
                public StrictShapedRecipe fromJson(ResourceLocation id, JsonObject json) {
                    return new StrictShapedRecipe(RecipeSerializer.SHAPED_RECIPE.fromJson(id, json));
                }

                @Override
                public StrictShapedRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
                    return new StrictShapedRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf));
                }

                @Override
                public void toNetwork(FriendlyByteBuf buf, StrictShapedRecipe recipe) {
                    RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, recipe.delegate);
                }
            });

    private final ShapedRecipe delegate;

    public StrictShapedRecipe(ShapedRecipe delegate) {
        super(delegate.getId(), delegate.getGroup(), delegate.category(),
                delegate.getWidth(), delegate.getHeight(), delegate.getIngredients(),
                delegate.getResultItem(null), delegate.showNotification());
        this.delegate = delegate;
    }

    @Override
    public boolean matches(CraftingContainer inv, Level level) {
        int rw = getWidth();
        int rh = getHeight();
        for (int dx = 0; dx <= inv.getWidth() - rw; dx++) {
            for (int dy = 0; dy <= inv.getHeight() - rh; dy++) {
                if (matchesAt(inv, dx, dy)) return true;
            }
        }
        return false;
    }

    private boolean matchesAt(CraftingContainer inv, int startX, int startY) {
        int rw = getWidth();
        int rh = getHeight();
        var ingredients = getIngredients();
        for (int x = 0; x < inv.getWidth(); x++) {
            for (int y = 0; y < inv.getHeight(); y++) {
                int rx = x - startX;
                int ry = y - startY;
                Ingredient expected = (rx >= 0 && ry >= 0 && rx < rw && ry < rh)
                        ? ingredients.get(rx + ry * rw)
                        : Ingredient.EMPTY;
                if (!expected.test(inv.getItem(x + y * inv.getWidth()))) return false;
            }
        }
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }
}
