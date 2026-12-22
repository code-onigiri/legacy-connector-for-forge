package dev.modding.legacyconnector.v1_7_10.bridge;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;

public final class ExtraUtilitiesSigil1710 {
    private static final ResourceLocation SIGIL = new ResourceLocation("extrautilities", "divisionsigil");

    private ExtraUtilitiesSigil1710() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            var stack = e.getItemStack();
            if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && stack.hasTag()
                    && stack.getTag().contains("damage") && SIGIL.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                    && e.getLevel().getBlockState(e.getPos()).is(net.minecraft.world.level.block.Blocks.BEACON)) {
                // Let Forge call the sigil's useOn once, without opening the beacon menu first.
                e.setUseBlock(Event.Result.DENY);
            }
        });
    }
}
