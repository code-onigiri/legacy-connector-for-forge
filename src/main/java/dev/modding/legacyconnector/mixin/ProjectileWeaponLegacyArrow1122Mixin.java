package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A mod's 1.12 arrow fired from a vanilla bow in 1.20.1: {@code BowItem.releaseUsing} delegates arrow creation to {@code ArrowItem.createArrow}
 * and infinity checks to {@code ArrowItem.isInfinite}. Hosted 1.12 arrows create their own projectile and answer {@code isInfinite} here.
 */
@Mixin(BowItem.class)
public abstract class ProjectileWeaponLegacyArrow1122Mixin {
    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ArrowItem;createArrow(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/entity/projectile/AbstractArrow;"),
            require = 0)
    private AbstractArrow legacyconnector$legacyArrow(ArrowItem arrowItem, Level level, ItemStack ammo, LivingEntity shooter,
            Operation<AbstractArrow> original, @Local(argsOnly = true) ItemStack bow) {
        Projectile created = dev.modding.legacyconnector.v1_12_2.bridge.Arrows1122.create(level, shooter, bow, ammo, false);
        if (created instanceof AbstractArrow abstractArrow) return abstractArrow;
        return original.call(arrowItem, level, ammo, shooter);
    }

    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ArrowItem;isInfinite(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)Z",
            remap = false), require = 0)
    private boolean legacyconnector$legacyInfinite(ArrowItem arrowItem, ItemStack ammo, ItemStack bow, Player player,
            Operation<Boolean> original) {
        return original.call(arrowItem, ammo, bow, player)
                || dev.modding.legacyconnector.v1_12_2.bridge.Arrows1122.infinite(ammo, bow, player);
    }
}
