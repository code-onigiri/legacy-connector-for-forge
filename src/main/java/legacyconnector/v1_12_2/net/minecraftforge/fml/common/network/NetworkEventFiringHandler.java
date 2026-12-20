package legacyconnector.v1_12_2.net.minecraftforge.fml.common.network;

import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInboundHandlerAdapter;

/**
 * The handler at the end of an event-driven channel's pipeline, which in Forge 1.12 posted the channel's packets to its {@link FMLEventChannel}.
 * Here the packets reach the event channel directly (FmlChannelBridge1122); the handler is kept so mods that look it up in the pipeline (to reach
 * another mod's {@code eventChannel} and listen on it) find it.
 */
@ChannelHandler.Sharable
public class NetworkEventFiringHandler extends ChannelInboundHandlerAdapter {
    private final FMLEventChannel eventChannel;

    public NetworkEventFiringHandler(FMLEventChannel fmlEventChannel) {
        this.eventChannel = fmlEventChannel;
    }

    public FMLEventChannel mcc$eventChannel() {
        return eventChannel;
    }
}
