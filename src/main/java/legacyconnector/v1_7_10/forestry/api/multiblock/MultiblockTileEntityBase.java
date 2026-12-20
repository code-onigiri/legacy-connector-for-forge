// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.multiblock;

import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.network.NetworkManager;
import legacyconnector.v1_7_10.net.minecraft.network.Packet;
import legacyconnector.v1_7_10.net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity;
import legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates;

/** Base of a legacy multiblock part (alveary or farm block of an addon). Forestry 1.21's multiblocks are its own; such parts stand alone. */
public abstract class MultiblockTileEntityBase<T extends IMultiblockLogic> extends TileEntity implements IMultiblockComponent {
    private final T multiblockLogic;

    public MultiblockTileEntityBase(T multiblockLogic) {
        this.multiblockLogic = multiblockLogic;
    }

    public ChunkCoordinates getCoordinates() {
        return new ChunkCoordinates(xCoord, yCoord, zCoord);
    }

    public T getMultiblockLogic() {
        return multiblockLogic;
    }

    public abstract void onMachineAssembled(IMultiblockController controller, ChunkCoordinates minCoord, ChunkCoordinates maxCoord);

    public abstract void onMachineBroken();

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        if (multiblockLogic != null) multiblockLogic.readFromNBT(data);
    }

    @Override
    public void writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        if (multiblockLogic != null) multiblockLogic.writeToNBT(data);
    }

    @Override
    public boolean canUpdate() {
        return false;
    }

    @Override
    public final void invalidate() {
        super.invalidate();
        if (multiblockLogic != null) multiblockLogic.invalidate(worldObj, this);
    }

    @Override
    public final void onChunkUnload() {
        super.onChunkUnload();
        if (multiblockLogic != null) multiblockLogic.onChunkUnload(worldObj, this);
    }

    @Override
    public final void validate() {
        super.validate();
        if (multiblockLogic != null) multiblockLogic.validate(worldObj, this);
    }

    @Override
    public final Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        encodeDescriptionPacket(tag);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, tag);
    }

    @Override
    public final void onDataPacket(NetworkManager network, S35PacketUpdateTileEntity packet) {
        decodeDescriptionPacket(packet.getNbtCompound());
    }

    protected void encodeDescriptionPacket(NBTTagCompound tag) {
        if (multiblockLogic != null) multiblockLogic.encodeDescriptionPacket(tag);
    }

    protected void decodeDescriptionPacket(NBTTagCompound tag) {
        if (multiblockLogic != null) multiblockLogic.decodeDescriptionPacket(tag);
    }
}
