package dev.modding.legacyconnector.mixin;

import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.MonsterRoomFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.DUNGEON_SPAWNER}): 1.12.2 coremods act on a dungeon's spawner once it is set up (the last
 * step of {@code WorldGenDungeons.generate}, which 1.21's monster room continues; legacy dungeons are placed by it too). A no-op without such a hook.
 */
@CoremodHook
@Mixin(MonsterRoomFeature.class)
public abstract class MonsterRoomHookGame1122bMixin {
    @Inject(method = "place", at = @At("RETURN"), require = 0)
    private void legacyconnector$coremodG2bDungeonSpawner(FeaturePlaceContext<NoneFeatureConfiguration> context, CallbackInfoReturnable<Boolean> cir) {
        if (CoremodSitesGame1122b.DUNGEON_SPAWNER.listed() && cir.getReturnValueZ()) {
            CoremodSitesGame1122b.dungeonSpawner(context.level(), context.origin(), context.random());
        }
    }
}
