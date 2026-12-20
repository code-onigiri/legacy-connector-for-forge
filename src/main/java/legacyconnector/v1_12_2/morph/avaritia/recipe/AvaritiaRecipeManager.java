package legacyconnector.v1_12_2.morph.avaritia.recipe;

import java.util.AbstractMap;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_12_2.morph.avaritia.recipe.extreme.IExtremeRecipe;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.server.ServerLifecycleHooks;

public class AvaritiaRecipeManager {
    public static final Map<ResourceLocation, IExtremeRecipe> EXTREME_RECIPES = new AbstractMap<>() {
        private Collection<Recipe<?>> previous;
        private Map<ResourceLocation, IExtremeRecipe> current = Map.of();

        private synchronized Map<ResourceLocation, IExtremeRecipe> recipes() {
            Level level = currentLevel();
            if (level == null) {
                previous = null;
                current = Map.of();
                return current;
            }
            var entries = level.getRecipeManager().getRecipes();
            if (entries != previous) {
                var rebuilt = new LinkedHashMap<ResourceLocation, IExtremeRecipe>();
                for (var recipe : entries) {
                    if (isTier4(recipe)) {
                        var id = new ResourceLocation(recipe.getId().toString());
                        rebuilt.put(id, new NativeExtremeRecipe(id, recipe));
                    }
                }
                current = java.util.Collections.unmodifiableMap(rebuilt);
                previous = entries;
            }
            return current;
        }

        private static boolean isTier4(Recipe<?> recipe) {
            try {
                var m = recipe.getClass().getMethod("getTier");
                return m.invoke(recipe) instanceof Integer tier && tier == 4;
            } catch (Throwable ignored) {
                return false;
            }
        }

        @Override public IExtremeRecipe get(Object key) { return recipes().get(key); }
        @Override public Set<Entry<ResourceLocation, IExtremeRecipe>> entrySet() { return recipes().entrySet(); }
    };

    static Level currentLevel() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) return server.overworld();
        return FMLEnvironment.dist == Dist.CLIENT ? Client.level() : null;
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static class Client {
        static Level level() { return net.minecraft.client.Minecraft.getInstance().level; }
    }
}
