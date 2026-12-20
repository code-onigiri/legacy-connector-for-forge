package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;

/**
 * A custom stat the layer registered ahead for a legacy mod that the mod then registers itself:
 * the entry is already the very id, so the registration answers it instead of failing on the duplicate (or on the frozen
 * registry). Any other value, and every other registry, keeps vanilla's checks.
 */
@Mixin(MappedRegistry.class)
public abstract class CustomStatReregisterMixin<T> {
    @WrapMethod(method = "register(Lnet/minecraft/resources/ResourceKey;Ljava/lang/Object;Lcom/mojang/serialization/Lifecycle;)Lnet/minecraft/core/Holder$Reference;",
            require = 0)
    @SuppressWarnings("unchecked")
    private Holder.Reference<T> legacyconnector$statRegisteredAhead(ResourceKey<T> key, T value, Lifecycle lifecycle, Operation<Holder.Reference<T>> original) {
        MappedRegistry<T> self = (MappedRegistry<T>) (Object) this;
        if (value instanceof ResourceLocation id && self.key().equals(Registries.CUSTOM_STAT) && id.equals(key.location())) {
            var present = self.getHolder(key);
            if (present.isPresent() && id.equals(present.get().value())) return present.get();
        }
        return original.call(key, value, lifecycle);
    }
}
