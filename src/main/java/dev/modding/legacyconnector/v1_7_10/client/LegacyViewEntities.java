package dev.modding.legacyconnector.v1_7_10.client;

import java.util.Map;
import java.util.WeakHashMap;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Camera entities a mod builds itself, with no world (1.7.10 mods set {@code Minecraft.renderViewEntity} to their own entity to move the view:
 * Thermal Dynamics' duct transport slides a camera along the duct between ticks). Such an entity has no modern entity, and the modern camera
 * needs one: each gets a client-only stand-in, never added to the level, that takes the legacy entity's position, previous position and
 * rotation whenever the mod sets it as the view. The eye is where 1.7.10's {@code EntityRenderer.orientCamera} put it: {@code posY + 1.62 -
 * yOffset} (the client player's posY was already at eye level, yOffset 1.62).
 */
public final class LegacyViewEntities {
    private LegacyViewEntities() {}

    private static final double EYE = 1.62;

    private static final Map<Entity, Stand> VIEWS = new WeakHashMap<>();

    /** The stand-in following {@code legacy}, placed where its view is now; null without a client level. */
    public static net.minecraft.world.entity.Entity view(Entity legacy) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return null;
        Stand stand;
        synchronized (VIEWS) {
            stand = VIEWS.get(legacy);
            if (stand == null || stand.level() != level) {
                stand = new Stand(level);
                VIEWS.put(legacy, stand);
            }
        }
        double eye = EYE - legacy.yOffset;
        double x = Entity.mcc$get$posX(legacy), y = Entity.mcc$get$posY(legacy) + eye, z = Entity.mcc$get$posZ(legacy);
        stand.setPos(x, y, z);
        stand.xo = Entity.mcc$get$prevPosX(legacy);
        stand.yo = Entity.mcc$get$prevPosY(legacy) + eye;
        stand.zo = Entity.mcc$get$prevPosZ(legacy);
        stand.xOld = stand.xo;
        stand.yOld = stand.yo;
        stand.zOld = stand.zo;
        stand.setYRot(Entity.mcc$get$rotationYaw(legacy));
        stand.setXRot(Entity.mcc$get$rotationPitch(legacy));
        stand.yRotO = Entity.mcc$get$prevRotationYaw(legacy);
        stand.xRotO = Entity.mcc$get$prevRotationPitch(legacy);
        return stand;
    }

    /** A bodiless entity (no size, so the eye is at its position) that is never ticked, saved or sent. */
    static final class Stand extends net.minecraft.world.entity.Entity {
        Stand(Level level) {
            super(EntityType.MARKER, level);
            noPhysics = true;
        }

        @Override
        protected void defineSynchedData() {
        }

        @Override
        protected void readAdditionalSaveData(CompoundTag tag) {
        }

        @Override
        protected void addAdditionalSaveData(CompoundTag tag) {
        }
    }
}
