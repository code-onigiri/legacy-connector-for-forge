package dev.modding.legacyconnector.mixin.mixinextras;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** LP 0.10.0.77 iterates each adjacent-tile stream twice: demand and delivery must use the same tile order. */
@Pseudo
@Mixin(targets = "logisticspipes.pipes.basic.PowerSupplierHandler", remap = false)
public abstract class LogisticsPowerSupplierMixin {
    @Redirect(method = "update()V", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;iterator()Ljava/util/Iterator;"), remap = false)
    private Iterator<?> legacyconnector$adjacentTiles(Stream<?> stream, @Share("source") LocalRef<Stream<?>> source,
            @Share("tiles") LocalRef<List<?>> tiles) {
        if (source.get() != stream) {
            source.set(stream);
            tiles.set(stream.toList());
        }
        return tiles.get().iterator();
    }
}
