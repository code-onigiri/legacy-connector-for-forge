package legacyconnector.v1_12_2.cofh.api.energy;

/** The reference storage; same behaviour as Redstone Flux's, with the old package's return types. */
public class EnergyStorage extends legacyconnector.v1_12_2.cofh.redstoneflux.impl.EnergyStorage implements IEnergyStorage {
    public EnergyStorage(int capacity) {
        super(capacity);
    }

    public EnergyStorage(int capacity, int maxTransfer) {
        super(capacity, maxTransfer);
    }

    public EnergyStorage(int capacity, int maxReceive, int maxExtract) {
        super(capacity, maxReceive, maxExtract);
    }

    @Override
    public EnergyStorage readFromNBT(legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound nbt) {
        super.readFromNBT(nbt);
        return this;
    }

    @Override
    public EnergyStorage setCapacity(int capacity) {
        super.setCapacity(capacity);
        return this;
    }

    @Override
    public EnergyStorage setMaxTransfer(int maxTransfer) {
        super.setMaxTransfer(maxTransfer);
        return this;
    }

    @Override
    public EnergyStorage setMaxReceive(int maxReceive) {
        super.setMaxReceive(maxReceive);
        return this;
    }

    @Override
    public EnergyStorage setMaxExtract(int maxExtract) {
        super.setMaxExtract(maxExtract);
        return this;
    }
}
