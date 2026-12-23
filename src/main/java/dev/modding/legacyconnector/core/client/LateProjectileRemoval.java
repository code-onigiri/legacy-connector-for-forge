package dev.modding.legacyconnector.core.client;

import it.unimi.dsi.fastutil.ints.IntConsumer;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.common.MinecraftForge;
import dev.modding.legacyconnector.util.LegacyCallers;
import dev.modding.legacyconnector.v1_12_2.entity.ProjectileHost1122;
import dev.modding.legacyconnector.v1_7_10.entity.LegacyProjectileHost;

/**
 * The client flies its own copy of a legacy projectile and runs {@code onImpact} on it, where mods draw their impact particles. Up to 1.16.5 the server
 * queued the removal of an entity per player ({@code EntityPlayerMP.destroyedItemsNetCache}, {@code ServerPlayer.entitiesToRemove}) and sent it on that player's next tick, which gave the copy
 * the time for its own impact. 1.21 sends it in the tick of the server's impact ({@code ServerEntity.removePairing}), when the copy still has that tick
 * ahead of it. The copy of a legacy projectile therefore lives for one more tick after the packet.
 */
public final class LateProjectileRemoval {
    /** Entities whose removal is due, with their age when the packet came. Game thread only. */
    private static final Map<Entity, int[]> HELD = new IdentityHashMap<>();
    /** Client ticks after which an entity that does not tick (frozen, outside the ticking chunks) is removed all the same. */
    static final int LIMIT = 3;

    private LateProjectileRemoval() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener((ClientTickEvent e) -> {
            if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
            if (!HELD.isEmpty()) release(Minecraft.getInstance().level);
        });
    }

    /** The removals of a packet: legacy projectiles are held back, the rest goes to {@code remove}. */
    public static IntConsumer filter(ClientLevel level, IntConsumer remove) {
        return id -> {
            Entity entity = level == null ? null : level.getEntity(id);
            if (entity != null && waits(entity)) HELD.putIfAbsent(entity, new int[] {entity.tickCount, 0});
            else remove.accept(id);
        };
    }

    private static boolean waits(Entity entity) {
        return entity instanceof LegacyProjectileHost || entity instanceof ProjectileHost1122
                || entity instanceof Projectile && queued(LegacyCallers.sourceVersion(entity.getClass()));
    }

    /** Whether the game of an in-place version queued removals (read in the 1.14.4, 1.15.2 and 1.16.5 mappings). */
    static boolean queued(String version) {
        return version.matches("1\\.1[3-6](\\..*)?");
    }

    private static void release(ClientLevel level) {
        HELD.entrySet().removeIf(e -> {
            Entity entity = e.getKey();
            if (entity.isRemoved() || entity.level() != level) return true;
            int[] held = e.getValue();
            if (!due(held[0], entity.tickCount, ++held[1])) return false;
            // by identity: the server may have sent the same entity again meanwhile, under the same id
            if (level.getEntity(entity.getId()) == entity) level.removeEntity(entity.getId(), Entity.RemovalReason.DISCARDED);
            return true;
        });
    }

    static boolean due(int ageAtPacket, int age, int ticksHeld) {
        return age > ageAtPacket || ticksHeld >= LIMIT;
    }
}
