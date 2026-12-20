package dev.modding.legacyconnector.mixin;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.WeatherCommand;
import net.minecraft.server.level.ServerLevel;
import dev.modding.legacyconnector.core.DimensionWeather;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** {@code /weather} run in a legacy mod dimension with weather of its own ({@link DimensionWeather}) sets that dimension's weather. */
@Mixin(WeatherCommand.class)
public abstract class WeatherCommandOwnWeatherMixin {
    @Redirect(method = {"setClear", "setRain", "setThunder"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;overworld()Lnet/minecraft/server/level/ServerLevel;"),
            require = 0)
    private static ServerLevel legacyconnector$weatherLevel(MinecraftServer server, CommandSourceStack source, int time) {
        return DimensionWeather.commandLevel(server, source);
    }
}
