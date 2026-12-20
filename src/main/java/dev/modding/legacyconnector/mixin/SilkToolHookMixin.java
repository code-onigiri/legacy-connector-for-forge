package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.SILK_TOUCH}): 1.7.10 coremods decided whether an entity mined with silk touch (1.21 reads it from
 * the tool in the loot table, so the drops are rolled with a copy of the tool that has silk touch added or taken off). A no-op without such hooks.
 */
@CoremodHook
@Mixin(Block.class)
public abstract class SilkToolHookMixin {
    @ModifyVariable(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;",
            at = @At("HEAD"), argsOnly = true, require = 0)
    private static ItemStack legacyconnector$coremodSilk(ItemStack tool, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) Entity entity) {
        return CoremodSitesWorld.SILK_TOUCH.listed() ? CoremodSitesWorld.silkTool(level, entity, tool) : tool;
    }
}
