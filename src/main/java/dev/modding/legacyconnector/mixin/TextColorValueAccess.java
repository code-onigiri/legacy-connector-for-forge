package dev.modding.legacyconnector.mixin;

import net.minecraft.network.chat.TextColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Up to 1.20.1 {@code TextColor} kept the whole int it was made from; 1.21.1's constructors keep the low 24 bits. Mods that parse {@code #AARRGGBB}
 * into a {@code TextColor} and read the alpha back ({@code getValue() >>> 24}, tooltip backgrounds and borders) lost it. A legacy {@code fromRgb}
 * ({@code RoundCompat.fromRgb}) writes the whole value back through this setter; the game's own colours stay as 1.21.1 makes them.
 */
@Mixin(TextColor.class)
public interface TextColorValueAccess {
    @Mutable @Accessor("value") void legacyconnector$setValue(int value);
}
