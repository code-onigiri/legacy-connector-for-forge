package legacyconnector.v1_12_2.cofh.api.energy;

public interface IEnergyTransport extends IEnergyProvider, IEnergyReceiver {
    @Override
    int getEnergyStored(legacyconnector.v1_12_2.net.minecraft.util.EnumFacing from);

    InterfaceType getTransportState(legacyconnector.v1_12_2.net.minecraft.util.EnumFacing from);

    boolean setTransportState(InterfaceType state, legacyconnector.v1_12_2.net.minecraft.util.EnumFacing from);

    enum InterfaceType {
        SEND, RECEIVE, BALANCE;

        public InterfaceType getOpposite() {
            return this == BALANCE ? BALANCE : this == SEND ? RECEIVE : SEND;
        }

        public InterfaceType rotate() {
            return rotate(true);
        }

        public InterfaceType rotate(boolean forward) {
            InterfaceType[] v = values();
            return v[Math.floorMod(ordinal() + (forward ? 1 : -1), v.length)];
        }
    }
}
