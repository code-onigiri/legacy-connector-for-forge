// Run via legacyconnector.serverDevScript with IC2 Experimental 2.2.828.
(function () {
    var Turbine = Java.type('ic2.core.block.kineticgenerator.tileentity.TileEntitySteamKineticGenerator');
    var Tag = Java.type('legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound');
    var fluids = Java.type('legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidRegistry');
    var directions = Java.type('legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection');
    ['ic2steam', 'ic2superheatedsteam'].forEach(function (name) {
        var turbine = new Turbine(), tag = new Tag();
        var side = turbine.getFacing() < 2 ? directions.NORTH : directions.UP;
        turbine.getTank().fill(fluids.getFluidStack('ic2distilledwater', 137), true);
        if (turbine.fill(side, fluids.getFluidStack(name, 1910), true) !== 1910) throw Error('steam not accepted');
        turbine.writeToNBT(tag);
        var restored = new Turbine();
        restored.readFromNBT(tag);
        var tanks = restored.getTankInfo(side);
        if (!tanks[0].fluid || !tanks[1].fluid || tanks[0].fluid.amount !== 137 || tanks[1].fluid.amount !== 1910
                || tanks[0].fluid.getFluid().getName() != 'ic2distilledwater' || tanks[1].fluid.getFluid().getName() != name)
            throw Error('mixed turbine tanks: ' + tag);
    });
    print('IC2 steam: OK');
})();
