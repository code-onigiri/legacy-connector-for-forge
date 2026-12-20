package dev.modding.legacyconnector.mixin;

import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A player's own client learns who rides the player. The tracker sends passenger changes only to the players tracking an entity, never to the
 * entity itself; nothing in vanilla rides a player, but legacy mobs do (a mob that latches onto the player with {@code startRiding(player)}), and
 * 1.12 and 1.7.10 sent the change to the ridden player too. Without it that player's client never saw the mob mount and drew it frozen where it
 * jumped on (the server stops sending a passenger's own position).
 */
@Mixin(Entity.class)
public abstract class PlayerPassengersSelfSyncMixin {
    @Inject(method = {"addPassenger", "removePassenger"}, at = @At("TAIL"))
    private void legacyconnector$tellRiddenPlayer(Entity passenger, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && player.connection != null) {
            player.connection.send(new ClientboundSetPassengersPacket(player));
        }
    }
}
