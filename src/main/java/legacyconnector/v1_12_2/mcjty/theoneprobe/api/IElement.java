package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IElement {
    void render(int x, int y);

    int getWidth();

    int getHeight();

    void toBytes(io.netty.buffer.ByteBuf buf);

    int getID();
}
