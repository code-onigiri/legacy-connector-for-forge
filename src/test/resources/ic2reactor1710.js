// Run via legacyconnector.serverDevScript with IC2 Experimental 2.2.828 in an overworld without chambers at spawn.
(function () {
    var level = server.overworld(), pos = level.getSharedSpawnPos();
    var items = Java.type('ic2.core.Ic2Items');
    var reactor = new (Java.type('ic2.core.block.reactor.tileentity.TileEntityNuclearReactorElectric'))();
    reactor.setItemAt(1, 1, items.reactorUraniumSimple.copy());
    reactor.setItemAt(1, 5, items.reactorVent.copy());
    var data = new (Java.type('legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound'))();
    reactor.writeToNBT(data);
    var saved = new (Java.type('net.minecraft.nbt.CompoundTag'))();
    saved.put('legacy', data.mcc$modern());
    var block = items.nuclearReactor.mcc$modern().getItem().getBlock();
    var host = new (Java.type('dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockEntity'))(pos, block.defaultBlockState());
    host.load(saved);
    host.setLevel(level);
    try {
        var restored = host.legacy();
        if (restored.getReactorSize() !== 3 || !items.reactorUraniumSimple.isItemEqual(restored.getItemAt(1, 1))
                || !items.reactorVent.isItemEqual(restored.getItemAt(1, 5)))
            throw Error('reactor fuel or vent moved during NBT reload');
        print('IC2 reactor: OK');
    } finally {
        host.setRemoved();
    }
})();
