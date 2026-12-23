package dev.modding.legacyconnector.core;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * The recipe manager of the latest reload, with its registries, as soon as it has applied: what runs later in the same reload (advancements are built
 * before the server swaps the new managers in, and at the first start there is no server yet) reads the recipes it is loaded with.
 */
public final class ReloadRecipes {
    private static volatile RecipeManager manager;

    static { WorldStateReset.onServerStopped(() -> manager = null); }

    private ReloadRecipes() {}

    /** The recipe manager has applied its recipes. */
    public static void applied(RecipeManager recipes) {
        manager = recipes;
    }

    /** The recipe manager of the latest reload, else the running server's, or null. */
    public static RecipeManager manager() {
        RecipeManager m = manager;
        if (m != null) return m;
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.getRecipeManager();
    }

    public static RegistryAccess registries() {
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.registryAccess();
    }
}
