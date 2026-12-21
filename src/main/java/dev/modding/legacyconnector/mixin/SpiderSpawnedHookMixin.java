package dev.modding.legacyconnector.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesMobs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesMobs.SPAWNED_SPIDER}): 1.7.10 coremods ran a hook at the end of {@code EntitySpider.onSpawnWithEgg}
 * ({@code func_110161_a}), after the class's own spawn setup. Its place is the end of {@code net.minecraft.world.entity.monster.Spider.finalizeSpawn}. A no-op without such a hook.
 */
@CoremodHook
@Mixin(net.minecraft.world.entity.monster.Spider.class)
public abstract class SpiderSpawnedHookMixin {
    @Inject(method = "finalizeSpawn", at = @At("RETURN"), require = 0)
    private void legacyconnector$coremodSpawnedSpider(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType type, SpawnGroupData data,
            CompoundTag spawnTag, CallbackInfoReturnable<SpawnGroupData> cir) {
        if (CoremodSitesMobs.SPAWNED_SPIDER.site().listed()) CoremodSitesMobs.spawned(CoremodSitesMobs.SPAWNED_SPIDER, (Mob) (Object) this, level);
    }
}
