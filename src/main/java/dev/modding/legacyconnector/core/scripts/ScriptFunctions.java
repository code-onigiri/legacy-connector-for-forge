package dev.modding.legacyconnector.core.scripts;

import java.util.Map;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.util.thread.EffectiveSide;

/**
 * Script functions of legacy scripts (CraftTweaker / MineTweaker recipe functions and actions, ingredient transformers and conditions,
 * advanced tooltips, entity drop functions), called from the native hooks: the script recipes' result and remainders
 * ({@code ScriptCraftingRecipe}), the script ingredient's test ({@code ScriptIngredient}), the item tooltip event and the living-drops event.
 * A recipe or ingredient names its function by key ({@code <version>/<file>#<n>}: the n-th function the file's run handed over); the runtime
 * that ran the scripts answers the keys ({@code compat/kubejs/ZenFunctions}), one for the server's run and one for the client's own run of
 * the same files (tooltips, and ingredient conditions in recipe viewers). Without a runner, or for a key it does not know, every call
 * answers as if the script had no function there: the recipe's own result, the slot's own remainder, a matching ingredient, no line.
 */
public final class ScriptFunctions {
    /** The runtime's side of the calls. Each call may run script code; a runner serialises them itself. */
    public interface Runner {
        /** A recipe function: the result for {@code output} with the marked inputs; null for "no result" (the recipe makes nothing). */
        ItemStack recipe(String key, ItemStack output, Map<String, ItemStack> marked, Player player) throws Unknown;

        /** A recipe action, run once per craft by a player. */
        void action(String key, ItemStack output, Player player) throws Unknown;

        /** A transformer: what the slot holding {@code stack} holds after crafting (empty: nothing). */
        ItemStack transform(String key, ItemStack stack, Player player) throws Unknown;

        /** An ingredient condition. */
        boolean condition(String key, ItemStack stack) throws Unknown;

        /** A tooltip function: the line to add, or null for none. */
        String tooltip(String key, ItemStack stack) throws Unknown;

        /** An entity drop function: the stack to drop, or null / empty for none. */
        ItemStack drop(String key, LivingEntity entity, DamageSource source) throws Unknown;
    }

    /** Thrown by a runner for a key it does not know, or when the function failed (it has logged that): the hook's own answer applies. */
    public static final class Unknown extends Exception {
        public Unknown() {
            super(null, null, false, false);
        }
    }

    private static volatile Runner server;
    private static volatile Runner client;

    private ScriptFunctions() {}

    /** The functions of the server's script run (each run sets them anew). */
    public static void server(Runner runner) {
        server = runner;
    }

    /** The functions of the client's own run of the scripts. */
    public static void client(Runner runner) {
        client = runner;
    }

    /** The runner of the side this thread belongs to. */
    static Runner runner() {
        return EffectiveSide.get() == LogicalSide.CLIENT ? client : server;
    }

    /** The client's runner (tooltips). */
    public static Runner clientRunner() {
        return client;
    }
}
