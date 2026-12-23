package legacyconnector.v1_12_2.net.minecraftforge.event.entity.living;

import legacyconnector.v1_12_2.net.minecraft.entity.EntityLiving;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event;

/** How many of a mob may spawn together: a handler that sets the size must also set the result to ALLOW, else the mob's own size counts. */
@Event.HasResult
public class LivingPackSizeEvent extends LivingEvent {
    private int maxPackSize;

    public LivingPackSizeEvent(EntityLiving entity) {
        super(entity);
    }

    public int getMaxPackSize() {
        return maxPackSize;
    }

    public void setMaxPackSize(int maxPackSize) {
        this.maxPackSize = maxPackSize;
    }
}
