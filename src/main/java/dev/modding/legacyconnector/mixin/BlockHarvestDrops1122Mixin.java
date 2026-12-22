package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.modding.legacyconnector.v1_12_2.bridge.EventBridge1122;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Block.class)
public abstract class BlockHarvestDrops1122Mixin {
    // Loot previews also call getDrops; only the list about to spawn belongs to a harvest.
    @ModifyExpressionValue(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private static List<ItemStack> legacyconnector$harvest(List<ItemStack> drops, BlockState state, Level level, BlockPos pos,
            BlockEntity tile, Entity breaker, ItemStack tool, boolean dropExperience) {
        return breaker instanceof Player player && level instanceof ServerLevel server
                ? EventBridge1122.harvest(drops, state, server, pos, player, tool) : drops;
    }
}
