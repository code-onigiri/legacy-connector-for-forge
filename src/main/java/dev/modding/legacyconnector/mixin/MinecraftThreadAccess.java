package dev.modding.legacyconnector.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The thread the client runs on, which 1.7.10 kept in {@code Minecraft.mcThread}. */
@Mixin(Minecraft.class)
public interface MinecraftThreadAccess {
    @Accessor("gameThread") Thread legacyconnector$gameThread();
}
