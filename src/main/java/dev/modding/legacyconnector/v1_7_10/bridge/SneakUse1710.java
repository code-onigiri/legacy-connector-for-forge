package dev.modding.legacyconnector.v1_7_10.bridge;

import net.minecraft.world.InteractionHand;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;

/**
 * 1.7.10's sneak rule for right clicks on a block: for legacy blocks the off-hand does not block sneaking right-clicks.
 */
public final class SneakUse1710 {
    private SneakUse1710() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, (PlayerInteractEvent.RightClickBlock e) -> {
            if (e.getHand() != InteractionHand.MAIN_HAND || e.getUseBlock() != Event.Result.DEFAULT) return;
            var player = e.getEntity();
            if (!player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty() || player.getOffhandItem().isEmpty()) return;
            if (e.getLevel().getBlockState(e.getPos()).getBlock() instanceof LegacyBlockAdapter) e.setUseBlock(Event.Result.ALLOW);
        });
    }
}
