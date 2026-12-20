package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The tool a player is breaking a legacy block with, as it was before the break. The game damages the tool (and may break it) between
 * {@code playerWillDestroy} (legacy {@code onBlockHarvested}) and {@code onDestroyedByPlayer} (legacy {@code removedByPlayer}), in 1.7.10 as
 * in NeoForge, so a mod that asks for the held item while its block is removed sees an empty hand when the last durability point was used.
 * This keeps a copy of the main-hand stack from the start of the break, for the same player and game tick only: on the server for every
 * block (NeoForge's break event comes before the block's own code and the tool damage: 1.12.2, Beta, vanilla and modern blocks), and on both
 * sides for 1.7.10 blocks ({@code playerWillDestroy}).
 */
public final class BreakingTool {
    private record Use(ItemStack tool, long time) {}

    private static final Map<Player, Use> USES = new com.google.common.collect.MapMaker().weakKeys().makeMap(); // identity: Entity.equals compares ids (client and server twins)

    private static volatile boolean listening;

    private BreakingTool() {}

    /** Records the tool of every server-side block break (once per launch; called from the mod's constructor). */
    public static synchronized void register() {
        if (listening) return;
        listening = true;
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.HIGHEST, true,
                (net.minecraftforge.event.level.BlockEvent.BreakEvent e) -> record(e.getPlayer()));
    }

    /** Called from {@code playerWillDestroy} of a legacy block and from the server's break event. */
    public static void record(Player player) {
        if (player == null) return;
        ItemStack held = player.getMainHandItem();
        synchronized (USES) {
            if (held.isEmpty()) USES.remove(player);
            else USES.put(player, new Use(held.copy(), player.level().getGameTime()));
        }
    }

    /** The main-hand stack {@code player} started the current break with this tick, or empty. */
    public static ItemStack of(Player player) {
        if (player == null) return ItemStack.EMPTY;
        synchronized (USES) {
            Use use = USES.get(player);
            return use != null && use.time == player.level().getGameTime() ? use.tool : ItemStack.EMPTY;
        }
    }
}
