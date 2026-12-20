package dev.modding.legacyconnector.v1_12_2.entity;

import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.IThrowableEntity;
import net.minecraft.network.FriendlyByteBuf;
import org.slf4j.LoggerFactory;

/**
 * Spawn data of 1.12.2 hosts: the legacy class name for the fallback types (whose client-side host cannot know it otherwise), then
 * the thrower of an FML {@code IThrowableEntity}, then the initial legacy data-manager entries, then the payload of a legacy
 * {@code IEntityAdditionalSpawnData}, length-prefixed so a mod that reads a different amount than it wrote cannot corrupt the packet.
 *
 * <p>FML 1.12's entity spawn message carried the thrower's entity id for every {@code IThrowableEntity}, and the client called
 * {@code setThrower} with the entity of that id (null when the client has none) before the data-manager entries and {@code readSpawnData}.
 * Without it a projectile's client copy has no thrower, and whatever it derives from the thrower on the client (a team colour of its
 * particles, the shooter skipped by its own client-side hit test) comes out as for no thrower.
 */
public final class SpawnData1122 {
    private SpawnData1122() {}

    static void write(Host1122 host, Entity legacy, FriendlyByteBuf buf) {
        boolean fallback = Hosts1122.isFallback(host.mcc$self().getType());
        buf.writeBoolean(fallback);
        if (fallback) buf.writeUtf(legacy == null ? "" : legacy.getClass().getName());
        buf.writeVarInt(throwerId(legacy));
        buf.writeNbt(legacy == null ? null : DataSync1122.encode(legacy));
        if (legacy instanceof IEntityAdditionalSpawnData data) {
            var payload = io.netty.buffer.Unpooled.buffer();
            try {
                data.writeSpawnData(payload);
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
    }

    /** Client: returns the legacy object created from the class name for fallback types (else the given one). */
    static Entity read(Host1122 host, Entity legacy, FriendlyByteBuf buf) {
        boolean fallback = buf.readBoolean();
        if (fallback) {
            String name = buf.readUtf();
            if (legacy == null && !name.isEmpty()) {
                Class<?> cls = Hosts1122.loadLegacyClass(name);
                if (cls != null) {
                    // The add-entity packet has already placed this host. Legacy constructors normally
                    // run before placement, so their initial coordinates must not override the packet.
                    var entity = host.mcc$self();
                    var position = entity.position();
                    legacy = Hosts1122.construct(cls, host, entity.level());
                    if (!position.equals(entity.position())) entity.setPos(position.x, position.y, position.z);
                }
            }
        }
        applyThrower(legacy, host.mcc$self().level(), buf.readVarInt());
        var initialData = buf.readNbt();
        if (legacy != null) DataSync1122.apply(legacy, initialData);
        int length = buf.readVarInt();
        var payload = buf.readBytes(length);
        try {
            if (legacy instanceof IEntityAdditionalSpawnData data && length > 0) data.readSpawnData(payload);
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("LegacyConnector/Entities").warn("{} failed to read its spawn data: {}", legacy.getClass().getName(), e.toString());
        } finally {
            payload.release();
        }
        return legacy;
    }

    /** The thrower's entity id an {@code IThrowableEntity} is sent with, -2 for no thrower, -1 for an entity that is not one. */
    static int throwerId(Entity legacy) {
        if (!(legacy instanceof IThrowableEntity throwable)) return -1;
        try {
            Entity thrower = throwable.getThrower();
            return thrower == null ? -2 : thrower.getEntityId();
        } catch (RuntimeException | LinkageError e) {
            return -2;
        }
    }

    /** Client: FML's {@code setThrower} with the entity of the sent id, null when the client has none of it or none was sent. */
    static void applyThrower(Entity legacy, net.minecraft.world.level.Level level, int id) {
        if (id == -1 || !(legacy instanceof IThrowableEntity throwable)) return;
        net.minecraft.world.entity.Entity modern = id < 0 || level == null ? null : level.getEntity(id);
        try {
            throwable.setThrower(modern == null ? null : dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(modern));
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("LegacyConnector/Entities").debug("thrower of {} not applied: {}", legacy.getClass().getName(), e.toString());
        }
    }

    /** 1.12's group spawn data ({@code IEntityLivingData}) carried through the modern {@code SpawnGroupData} of a spawn group. */
    public record Group(legacyconnector.v1_12_2.net.minecraft.entity.IEntityLivingData data) implements net.minecraft.world.entity.SpawnGroupData {
        public static legacyconnector.v1_12_2.net.minecraft.entity.IEntityLivingData legacy(net.minecraft.world.entity.SpawnGroupData modern) {
            return modern instanceof Group g ? g.data() : null;
        }

        public static net.minecraft.world.entity.SpawnGroupData modern(legacyconnector.v1_12_2.net.minecraft.entity.IEntityLivingData legacy) {
            return legacy == null ? null : new Group(legacy);
        }
    }
}
