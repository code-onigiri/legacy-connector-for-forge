package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122.BED_EXPLOSION}): 1.12.2 coremods stood in for the explosion of a bed used where it cannot be slept
 * in ({@code BlockBed.onBlockActivated}). The same explosion of {@code BedBlock.useWithoutItem}; when a hook stood in, the game's explosion is left out. A
 * no-op without such hooks.
 */
@CoremodHook
@Mixin(BedBlock.class)
public abstract class BedBlockGame1122Mixin {
    @WrapOperation(method = "useWithoutItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;Lnet/minecraft/world/phys/Vec3;FZLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;"),
            require = 0)
    private Explosion legacyconnector$coremodBedExplosion(Level level, Entity source, DamageSource damage, ExplosionDamageCalculator calculator, Vec3 center,
            float power, boolean fire, Level.ExplosionInteraction interaction, Operation<Explosion> original) {
        if (CoremodSitesGame1122.BED_EXPLOSION.listed() && CoremodSitesGame1122.bedExploded(level, center)) return null;
        return original.call(level, source, damage, calculator, center, power, fire, interaction);
    }
}
