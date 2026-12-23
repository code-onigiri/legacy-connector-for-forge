package legacyconnector.v1_12_2.net.minecraftforge.event.entity.player;

import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Cancelable;

/** 1.8: a player right-clicks an entity, one event per click (1.9 split it by hand, {@link PlayerInteractEvent.EntityInteract}). */
@Cancelable
public class EntityInteractEvent extends PlayerEvent {
    public final Entity target;

    public EntityInteractEvent(EntityPlayer player, Entity target) {
        super(player);
        this.target = target;
    }
}
