package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.npc.Villager;
import dev.modding.legacyconnector.v1_7_10.bridge.VillagerBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge 1.7.10 ran the trade handlers for each villager as it made its trades; NeoForge's trade event is per profession, at load. */
@Mixin(Villager.class)
public abstract class VillagerOffersHookMixin {
    @Inject(method = "updateTrades", at = @At("TAIL"), require = 0)
    private void legacyconnector$legacyTradeHandlers(CallbackInfo ci) {
        VillagerBridge.offersMade((Villager) (Object) this);
    }
}
