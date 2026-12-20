package dev.modding.legacyconnector.mixin;

import java.util.List;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import dev.modding.legacyconnector.core.emulation.LegacyEmulation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Legacy emulation: the targets of ore features (any mod's ore configuration), see {@link LegacyEmulation#targets}. */
@Mixin(OreFeature.class)
public abstract class OreFeatureEmulationMixin {
    @Redirect(method = "doPlace", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD,
            target = "Lnet/minecraft/world/level/levelgen/feature/configurations/OreConfiguration;targetStates:Ljava/util/List;"), require = 0)
    private List<OreConfiguration.TargetBlockState> legacyconnector$targets(OreConfiguration config) {
        return LegacyEmulation.targets(config);
    }
}
