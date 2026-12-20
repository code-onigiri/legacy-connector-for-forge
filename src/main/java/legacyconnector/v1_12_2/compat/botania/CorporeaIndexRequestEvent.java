package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Cancelable;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event;

/** 1.12.2's event before an index serves a typed request. {@code indexSpark} is the hosted version's spark. */
@Cancelable
public class CorporeaIndexRequestEvent extends Event {
    public final EntityPlayerMP requester;
    public final String request;
    public int requestCount;
    public final Object indexSpark;

    public CorporeaIndexRequestEvent(EntityPlayerMP requester, String request, int count, Object indexSpark) {
        this.requester = requester;
        this.request = request;
        this.requestCount = count;
        this.indexSpark = indexSpark;
    }
}
