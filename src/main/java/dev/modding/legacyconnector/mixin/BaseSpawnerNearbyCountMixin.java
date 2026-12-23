package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A spawner's "max nearby entities" cap (1.12 {@code MobSpawnerBaseLogic}: entities of the spawned entity's class in the box; the modern
 * {@code BaseSpawner} counts the exact Java class of the entity it just made). Every legacy mod entity of a kind (monsters, mobs,
 * projectiles...) is one host class, so the cap counted every other legacy mod's monsters in range, and a spawner stayed shut in a
 * crowd of unrelated mod mobs (The Erebus: 6 bot flies shut an antlion spawner). The count of a hosted entity now holds only entities of
 * its own entity type, which is what the legacy class check meant; a native entity keeps the unchanged exact-class count.
 */
@Mixin(BaseSpawner.class)
public abstract class BaseSpawnerNearbyCountMixin {
    @SuppressWarnings({"unchecked", "rawtypes"})
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),
            require = 0)
    private List legacyconnector$sameTypeOnly(ServerLevel level, EntityTypeTest test, AABB box, Predicate filter, Operation<List> original,
            @Local Entity spawned) {
        List<Entity> found = original.call(level, test, box, filter);
        if (found.isEmpty() || !spawned.getClass().getName().startsWith("dev.modding.legacyconnector.")) return found;
        var type = spawned.getType();
        List<Entity> same = new java.util.ArrayList<>(found.size());
        for (Entity e : found) if (e.getType() == type) same.add(e);
        return same;
    }
}
