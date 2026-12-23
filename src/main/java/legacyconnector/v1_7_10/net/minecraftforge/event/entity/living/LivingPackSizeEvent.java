package legacyconnector.v1_7_10.net.minecraftforge.event.entity.living;

import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLiving;

/** How many of a mob may spawn together: a handler sets {@link #maxPackSize} and the result ALLOW, else the mob's own size counts. */
@Event.HasResult
public class LivingPackSizeEvent extends LivingEvent {
    public int maxPackSize;

    public LivingPackSizeEvent(EntityLiving entity) {
        super(entity);
    }
}
