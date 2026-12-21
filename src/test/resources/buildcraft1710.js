// Run via legacyconnector.serverDevScript in a BuildCraft 7.1.23 default overworld.
(function () {
    var mc = 'legacyconnector.v1_7_10.net.minecraft.';
    var level = server.overworld(), world = Java.type(mc + 'world.World').mcc$wrap(level);
    var blocks = Java.type(mc + 'init.Blocks'), items = Java.type(mc + 'init.Items');
    var Stack = Java.type(mc + 'item.ItemStack'), Tag = Java.type(mc + 'nbt.NBTTagCompound');
    var pick = new Stack(items.diamond_pickaxe);
    if (!pick.getItem().getToolClasses(pick).contains('pickaxe') || pick.getItem().getHarvestLevel(pick, 'pickaxe') !== 3)
        throw Error('diamond pickaxe not recognized');

    // A worker must answer without servicing a chunk request on this (waiting) server thread.
    var task = new (Java.type('java.util.concurrent.FutureTask'))(function () {
        return blocks.iron_ore.getDrops(world, 0, 64, 0, 0, 0);
    });
    new (Java.type('java.lang.Thread'))(task).start();
    var drops = task.get(3, Java.type('java.util.concurrent.TimeUnit').SECONDS);
    if (drops.size() !== 1 || drops.get(0).getItem() !== new Stack(blocks.iron_ore).getItem())
        throw Error('expected the 1.7.10 iron ore drop on the worker');

    var chest = new (Java.type(mc + 'tileentity.TileEntityChest'))(), tag = new Tag();
    chest.setCustomName('BCStore');
    chest.setInventorySlotContents(18, new Stack(items.emerald, 7, 0));
    chest.writeToNBT(tag);
    var copy = Java.type(mc + 'tileentity.TileEntity').createAndLoadEntity(tag);
    var stack = copy.getStackInSlot(18);
    if (String(copy.getInventoryName()) !== 'BCStore' || stack.getItem() !== items.emerald || stack.mcc$count() !== 7)
        throw Error('named chest did not round-trip');

    var source = level.getChunkSource().getGenerator().getBiomeSource();
    var keys = Java.from(source.possibleBiomes().toArray()).map(function (b) { return String(b.unwrapKey().get().location()); });
    ['desert', 'ocean'].forEach(function (kind) {
        if (keys.indexOf('buildcraft_energy:' + kind + '_oil_field') < 0) throw Error('missing oil biome: ' + kind);
    });
    print('BuildCraft 1.7.10: OK');
})();
