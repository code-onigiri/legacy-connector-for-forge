package dev.modding.legacyconnector.v1_7_10.entity;

import legacyconnector.v1_7_10.cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import net.minecraft.network.FriendlyByteBuf;
import org.slf4j.LoggerFactory;

/**
 * Spawn data of legacy hosts: the legacy class name for the fallback types (whose client-side host cannot know it
 * otherwise), then the payload of a legacy {@code IEntityAdditionalSpawnData}, length-prefixed so a mod that reads
 * a different amount than it wrote cannot corrupt the packet.
 */
final class LegacySpawnData {
    private LegacySpawnData() {}

    static void write(LegacyHost host, Entity legacy, FriendlyByteBuf buf) {
        boolean fallback = LegacyHosts.isFallback(host.mcc$self().getType());
        buf.writeBoolean(fallback);
        if (fallback) {
            // the class the client can build: the entity's own, or the vanilla superclass 1.7.10 sent an unregistered subclass as
            Class<?> client = legacy == null ? null : LegacyHosts.clientClass(legacy.getClass());
            buf.writeUtf(client == null ? "" : client.getName());
        }
        // the vanilla spawn packet's own extras (fireballs), length-prefixed like the mod payload
        var vanilla = dev.modding.legacyconnector.core.network.LegacyBuffers.buffer();
        try {
            if (legacy != null) legacy.mcc$writeSpawnExtra(vanilla);
        } catch (RuntimeException | LinkageError e) {
            vanilla.clear();
        }
        buf.writeVarInt(vanilla.readableBytes());
        buf.writeBytes(vanilla);
        vanilla.release();
        IEntityAdditionalSpawnData data = LegacySpawnExtras.of(legacy);
        if (data != null) {
            var payload = dev.modding.legacyconnector.core.network.LegacyBuffers.buffer();
            try {
                if (!writeGuava(legacy, payload)) data.writeSpawnData(payload);
            } catch (RuntimeException | LinkageError e) {
                LoggerFactory.getLogger("LegacyConnector/Entities").warn("{} failed to write its spawn data: {}", legacy.getClass().getName(), e.toString());
                payload.clear();
            }
            buf.writeVarInt(payload.readableBytes());
            buf.writeBytes(payload);
            payload.release();
        } else {
            buf.writeVarInt(0);
        }
        // 1.7.10's spawn packet named the shooter of arrows, fireballs and thrown items (S0E "thrower id"): clients read it as shootingEntity /
        // the thrower; a mod's client-side onUpdate (a bow arrow that heals or removes its shooter) otherwise sees none.
        net.minecraft.world.entity.Entity owner = ownerOf(legacy);
        buf.writeVarInt(owner == null ? -1 : owner.getId());
    }

    private static net.minecraft.world.entity.Entity ownerOf(Entity legacy) {
        Entity o = null;
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow a) o = legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow.mcc$get$shootingEntity(a);
        else if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityFireball f) o = f.shootingEntity;
        else if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityThrowable t) o = t.getThrower();
        else if (legacy instanceof legacyconnector.v1_7_10.cpw.mods.fml.common.registry.IThrowableEntity t) o = t.getThrower(); // FML's spawn message named it too
        return o == null ? null : o.mcc$entity;
    }

    private static void applyOwner(Entity legacy, net.minecraft.world.level.Level level, int id) {
        if (id < 0 || legacy == null || level == null) return;
        net.minecraft.world.entity.Entity modern = level.getEntity(id);
        if (modern == null) return;
        Entity owner = dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(modern);
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow a) legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow.mcc$set$shootingEntity(a, owner);
        else if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityFireball f) {
            if (owner instanceof legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase l) f.shootingEntity = l;
        } else if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityThrowable t) {
            if (owner instanceof legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase l) t.mcc$setThrower(l);
        } else if (legacy instanceof legacyconnector.v1_7_10.cpw.mods.fml.common.registry.IThrowableEntity t) {
            t.setThrower(owner);
        }
    }

    /** Client: returns the legacy object created from the class name for fallback types (else the given one). */
    static Entity read(LegacyHost host, Entity legacy, FriendlyByteBuf buf) {
        boolean fallback = buf.readBoolean();
        if (fallback) {
            String name = buf.readUtf();
            if (legacy == null && !name.isEmpty()) {
                Class<?> cls = LegacyHosts.loadLegacyClass(name);
                if (cls != null) legacy = LegacyHosts.construct(cls, host, host.mcc$self().level());
            }
        }
        int vanillaLength = buf.readVarInt();
        var vanilla = buf.readBytes(vanillaLength);
        try {
            if (legacy != null && vanillaLength > 0) legacy.mcc$readSpawnExtra(vanilla);
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("LegacyConnector/Entities").warn("{} failed to read its vanilla spawn data: {}", legacy.getClass().getName(), e.toString());
        } finally {
            vanilla.release();
        }
        int length = buf.readVarInt();
        var payload = buf.readBytes(length);
        try {
            IEntityAdditionalSpawnData data = length > 0 ? LegacySpawnExtras.of(legacy) : null;
            if (data != null && !readGuava(legacy, payload)) data.readSpawnData(payload);
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("LegacyConnector/Entities").warn("{} failed to read its spawn data: {}", legacy.getClass().getName(), e.toString());
        } finally {
            payload.release();
        }
        try {
            applyOwner(legacy, host.mcc$self().level(), buf.readVarInt());
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("LegacyConnector/Entities").debug("owner of {} not applied: {}", host, e.toString());
        }
        return legacy;
    }

    // 1.6.4 and older (Forge 6 to 9) took Guava's ByteArrayDataOutput/Input in the two methods; the shim interface takes a ByteBuf, so such a mod's
    // class does not implement it (calling it is an AbstractMethodError). The old form is found on the class and called with Guava streams.

    private static java.lang.reflect.Method guavaMethod(Class<?> type, String name, Class<?> arg) {
        for (Class<?> k = type; k != null && k != Object.class; k = k.getSuperclass()) {
            try {
                var m = k.getDeclaredMethod(name, arg);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
                // keep looking up the hierarchy
            } catch (LinkageError e) {
                return null;
            }
        }
        return null;
    }

    private static boolean writeGuava(Entity legacy, io.netty.buffer.ByteBuf payload) {
        var m = guavaMethod(legacy.getClass(), "writeSpawnData", com.google.common.io.ByteArrayDataOutput.class);
        if (m == null) return false;
        com.google.common.io.ByteArrayDataOutput out = com.google.common.io.ByteStreams.newDataOutput();
        try {
            m.invoke(legacy, out);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e.getCause() != null ? e.getCause() : e);
        }
        payload.writeBytes(out.toByteArray());
        return true;
    }

    private static boolean readGuava(Entity legacy, io.netty.buffer.ByteBuf payload) {
        var m = guavaMethod(legacy.getClass(), "readSpawnData", com.google.common.io.ByteArrayDataInput.class);
        if (m == null) return false;
        byte[] bytes = new byte[payload.readableBytes()];
        payload.readBytes(bytes);
        try {
            m.invoke(legacy, com.google.common.io.ByteStreams.newDataInput(bytes));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e.getCause() != null ? e.getCause() : e);
        }
        return true;
    }
}
