package dev.modding.legacyconnector.v1_12_2.bridge;

import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import net.minecraft.world.inventory.ContainerLevelAccess;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodFields;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.Site;

/**
 * Places of Minecraft 1.12.2's code where coremods put hooks, replayed at the 1.21 place (round 9, part E): the crafting table's container right after
 * it is made ({@code ContainerWorkbench.<init>}, after {@code super()}). A hook there is given the world and the table's position; when its transformer
 * stores the answer into a field it added to the container (the hook list's sixth column, {@link CoremodFields#storeOf}), the answer is kept as that
 * field's value of the container ({@link CoremodFields}: per object, where the coremod's other code, its reflection and its added accessors read it).
 *
 * <p>Two places run it: the legacy {@code ContainerWorkbench} (legacy code that opens a crafting grid makes one) and 1.21's {@code CraftingMenu} on the
 * server ({@code CraftingMenuHook1122r9EMixin}; the client's menu has no level or position, as 1.21 makes it without them). A no-op unless the loader
 * listed a hook for the key. Nothing here knows a mod.
 */
public final class CoremodSitesR9E1122 {
    private CoremodSitesR9E1122() {}

    private static final Class<?> WORLD = World.class;
    private static final Class<?> POS = BlockPos.class;

    /** The place: ContainerWorkbench's constructor, after the container's own {@code super()} ({@code aload 0} is the transformer's first kept instruction). */
    public static final String WORKBENCH_KEY = "net/minecraft/inventory/ContainerWorkbench.<init>(Lnet/minecraft/entity/player/InventoryPlayer;"
            + "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V#after:aload 0";

    /** Hooks that answer a value (an object of their own mod: the block's tile entity, a state); kept in the added field the transformer stored it into. */
    public static final Site WORKBENCH_VALUE = CoremodSites.site("crafting table container made: a value kept in a field the coremod added",
            new Class<?>[] {WORLD, POS}, WORKBENCH_KEY).returns(Object.class);

    /** Hooks of the same place that only act (void): called with the same values. */
    public static final Site WORKBENCH_ACT = CoremodSites.site("crafting table container made", new Class<?>[] {WORLD, POS}, WORKBENCH_KEY)
            .returns(void.class);

    /** Registers the places (their class initialises on first use; the hook report counts the places that exist when the server starts). */
    public static void touch() {
        WORKBENCH_VALUE.listed();
        WORKBENCH_ACT.listed();
    }

    /** Whether a hook is listed for the crafting table container (free; check before building values). */
    public static boolean workbenchListed() {
        return WORKBENCH_VALUE.listed() || WORKBENCH_ACT.listed();
    }

    /**
     * Runs the hooks of a crafting table container that was just made: {@code container} is the object the added field belongs to (the legacy container,
     * or 1.21's menu), {@code world} and {@code pos} the table's.
     */
    public static void workbenchMade(Object container, World world, BlockPos pos) {
        if (container == null) return;
        if (WORKBENCH_ACT.listed() && WORKBENCH_ACT.active()) WORKBENCH_ACT.fire(world, pos);
        if (!WORKBENCH_VALUE.listed() || !WORKBENCH_VALUE.active()) return;
        Object[] answer = WORKBENCH_VALUE.answer(world, pos);
        if (answer == null) return;
        String field = CoremodFields.storeOf(WORKBENCH_KEY);
        if (field != null) CoremodFields.put(container, answer[0], field);
    }

    /** 1.21's crafting menu was made with {@code access}: on the server its level and the table's position, on the client none (nothing runs). */
    public static void menuMade(Object menu, ContainerLevelAccess access) {
        if (menu == null || access == null || !workbenchListed()) return;
        access.execute((level, pos) -> {
            if (level == null || pos == null) return;
            workbenchMade(menu, WorldBridge1122.wrap(level), BlockPos.mcc$of(pos));
        });
    }
}
