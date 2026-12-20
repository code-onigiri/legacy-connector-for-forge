package dev.modding.legacyconnector.core;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Drops any recipe whose serializer fails network encoding before recipes are synced to clients.
 */
public final class RecipeSyncGuard {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Recipes");
    private static boolean registered;

    private RecipeSyncGuard() {}

    public static synchronized void register() {
        if (registered) return;
        registered = true;
        MinecraftForge.EVENT_BUS.addListener((OnDatapackSyncEvent e) -> clean(
                e.getPlayerList().getServer().getRecipeManager(),
                e.getPlayerList().getServer().registryAccess()));
    }

    private static void clean(RecipeManager manager, RegistryAccess access) {
        List<Recipe<?>> keep = new ArrayList<>();
        List<String> dropped = new ArrayList<>();
        for (Recipe<?> recipe : manager.getRecipes()) {
            RuntimeException failure = failure(recipe, access);
            if (failure == null) {
                keep.add(recipe);
            } else {
                if (dropped.size() < 20) {
                    LOG.warn("Recipe {} (serializer {}) cannot be encoded: {}", recipe.getId(), serializerName(recipe), failure.toString());
                }
                dropped.add(recipe.getId().toString());
            }
        }
        if (dropped.isEmpty()) return;
        manager.replaceRecipes(keep);
        LOG.warn("Dropped {} recipe(s) that cannot be encoded: {}", dropped.size(), dropped);
    }

    static boolean sendable(Recipe<?> recipe, RegistryAccess access) {
        return failure(recipe, access) == null;
    }

    private static String serializerName(Recipe<?> recipe) {
        try {
            return String.valueOf(BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer()));
        } catch (RuntimeException e) {
            return "?";
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static RuntimeException failure(Recipe<?> recipe, RegistryAccess access) {
        try {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                ((RecipeSerializer) recipe.getSerializer()).toNetwork(buf, recipe);
            } finally {
                buf.release();
            }
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }
}
