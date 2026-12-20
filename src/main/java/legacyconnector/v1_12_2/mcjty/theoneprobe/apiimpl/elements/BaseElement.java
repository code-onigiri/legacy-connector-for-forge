package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.elements;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IElement;

/** The elements the probe info is made of: they only describe content (Jade draws it), so rendering and the wire format are empty. */
public abstract class BaseElement implements IElement {
    @Override
    public void render(int x, int y) {
    }

    @Override
    public int getWidth() {
        return 0;
    }

    @Override
    public int getHeight() {
        return 0;
    }

    @Override
    public void toBytes(io.netty.buffer.ByteBuf buf) {
    }
}
