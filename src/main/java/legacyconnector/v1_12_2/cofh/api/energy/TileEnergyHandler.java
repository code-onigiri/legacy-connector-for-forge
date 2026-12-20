package legacyconnector.v1_12_2.cofh.api.energy;

/** The reference RF tile: a 32000 RF storage saved under "Energy". Its own class because mods read {@code storage} with this package's type. */
public class TileEnergyHandler extends legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity implements IEnergyReceiver, IEnergyProvider {
    protected EnergyStorage storage = new EnergyStorage(32000);

    @Override
    public void readFromNBT(legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound nbt) {
        super.readFromNBT(nbt);
        storage.readFromNBT(nbt);
    }

    @Override
    public legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound writeToNBT(legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound nbt) {
        super.writeToNBT(nbt);
        storage.writeToNBT(nbt);
        return nbt;
    }

    @Override
    public boolean canConnectEnergy(legacyconnector.v1_12_2.net.minecraft.util.EnumFacing from) {
        return true;
    }

    @Override
    public int receiveEnergy(legacyconnector.v1_12_2.net.minecraft.util.EnumFacing from, int maxReceive, boolean simulate) {
        return storage.receiveEnergy(maxReceive, simulate);
    }

    @Override
    public int extractEnergy(legacyconnector.v1_12_2.net.minecraft.util.EnumFacing from, int maxExtract, boolean simulate) {
        return storage.extractEnergy(maxExtract, simulate);
    }

    @Override
    public int getEnergyStored(legacyconnector.v1_12_2.net.minecraft.util.EnumFacing from) {
        return storage.getEnergyStored();
    }

    @Override
    public int getMaxEnergyStored(legacyconnector.v1_12_2.net.minecraft.util.EnumFacing from) {
        return storage.getMaxEnergyStored();
    }
}
