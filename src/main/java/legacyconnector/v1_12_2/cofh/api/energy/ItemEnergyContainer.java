package legacyconnector.v1_12_2.cofh.api.energy;

/** The reference RF item (energy in the stack's "Energy" tag), with the old package's return types. */
public class ItemEnergyContainer extends legacyconnector.v1_12_2.cofh.redstoneflux.impl.ItemEnergyContainer implements IEnergyContainerItem {
    public ItemEnergyContainer() {
    }

    public ItemEnergyContainer(int capacity) {
        super(capacity);
    }

    public ItemEnergyContainer(int capacity, int maxTransfer) {
        super(capacity, maxTransfer);
    }

    public ItemEnergyContainer(int capacity, int maxReceive, int maxExtract) {
        super(capacity, maxReceive, maxExtract);
    }

    @Override
    public ItemEnergyContainer setCapacity(int capacity) {
        super.setCapacity(capacity);
        return this;
    }

    @Override
    public ItemEnergyContainer setMaxTransfer(int maxTransfer) {
        super.setMaxTransfer(maxTransfer);
        return this;
    }

    @Override
    public ItemEnergyContainer setMaxReceive(int maxReceive) {
        super.setMaxReceive(maxReceive);
        return this;
    }

    @Override
    public ItemEnergyContainer setMaxExtract(int maxExtract) {
        super.setMaxExtract(maxExtract);
        return this;
    }
}
