package dev.modding.legacyconnector.core.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

/** The shooter of a modern projectile as legacy code writes it: a field that can also be cleared ({@code Projectile.setOwner(null)} does nothing). */
public final class ProjectileOwner {
    private ProjectileOwner() {}

    public static void set(Projectile projectile, Entity owner) {
        if (owner != null) {
            projectile.setOwner(owner);
            return;
        }
        projectile.ownerUUID = null;
        projectile.cachedOwner = null;
    }
}
