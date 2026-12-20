package dev.modding.legacyconnector.mixin;

import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The old key of a legacy mod dimension ({@code legacyconnector:dim_<id>}, or {@code legacyconnector:dim/<id>} of a dimension that now has
 * a name, see {@code LegacyDimensions}) answers with the dimension's level: {@code /execute in legacyconnector:dim_100}, players saved
 * inside it, respawn points and scripts keep working after the rename. Only asked when no level has the key.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerLevelAliasMixin {
    @Shadow @Final private Map<ResourceKey<Level>, ServerLevel> levels;

    @Inject(method = "getLevel", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$levelAlias(ResourceKey<Level> key, CallbackInfoReturnable<ServerLevel> cir) {
        if (cir.getReturnValue() != null) return;
        ResourceKey<Level> current = LegacyDimensions.alias(key);
        if (current == null) current = dev.modding.legacyconnector.v1_12_2.dimension.Dimensions1122.alias(key);
        if (current != null) {
            ServerLevel level = levels.get(current);
            if (level != null) cir.setReturnValue(level);
        }
    }
}
