package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import dev.modding.legacyconnector.v1_12_2.bridge.StoredEnchantments1122;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@CoremodHook
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerHarvestTool1122Mixin {
    // Equipment-sensitive hooks compare against the held stack. After mineBlock it can be damaged or gone.
    @ModifyExpressionValue(method = "destroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack legacyconnector$harvestTool(ItemStack copy) {
        if (!copy.isEmpty() && CoremodSitesGame1122.ENCHANTMENT_MAP.active()) {
            ((StoredEnchantments1122.HarvestTool) (Object) copy).legacyconnector$snapshotEnchantments();
        }
        return copy;
    }
}
