// Run via serverDevScript twice on a disposable GT5U 5.09.31 world. Stop the server between runs.
(function () {
    var utility = Java.type('gregtech.api.util.GT_Utility');
    for (var mode = 0; mode <= 24; mode++) {
        var circuit = utility.getIntegratedCircuit(mode);
        var displayed = circuit.copy();
        displayed.mcc$setCount(1);
        if (circuit.mcc$count() !== 0 || circuit.getItemDamage() !== mode || displayed.getItemDamage() !== mode)
            throw Error('lost circuit selector ' + mode);
        displayed.mcc$setCount(0);
        displayed.setItemDamage(24 - mode);
        displayed.mcc$setCount(1);
        if (displayed.getItemDamage() !== 24 - mode) throw Error('lost reprogrammed circuit ' + mode);
    }
    print('GregTech circuit selectors: OK');
    var Items = Java.type('net.minecraft.world.item.Items');
    var live = new (Java.type('net.minecraft.world.item.ItemStack'))(Items.OAK_LOG);
    var view = Java.type('legacyconnector.v1_7_10.net.minecraft.item.ItemStack').mcc$wrap(live);
    view.setItemDamage(2);
    if (live.getItem() !== Items.BIRCH_LOG || view.getItemDamage() !== 2) throw Error('live log subtype did not change');
    view.mcc$setCount(0);
    view.setItemDamage(1);
    view.mcc$setCount(1);
    if (live.getItem() !== Items.SPRUCE_LOG || view.getItemDamage() !== 1) throw Error('revived log subtype did not change');
    print('Live stack variants: OK');
    var level = server.overworld(), pos = new (Java.type('net.minecraft.core.BlockPos'))(1608, 220, 1608);
    var writes = Java.type('dev.modding.legacyconnector.v1_7_10.bridge.DeferredGenWrites');
    var World = Java.type('legacyconnector.v1_7_10.net.minecraft.world.World'), world = World.mcc$wrap(level);
    var chunks = new (Java.type('java.util.ArrayList'))(), status = Java.type('net.minecraft.world.level.chunk.ChunkStatus');
    var Proto = Java.type('net.minecraft.world.level.chunk.ProtoChunk'), ChunkPos = Java.type('net.minecraft.world.level.ChunkPos');
    var empty = Java.type('net.minecraft.world.level.chunk.UpgradeData').EMPTY;
    var biomes = level.registryAccess().registryOrThrow(Java.type('net.minecraft.core.registries.Registries').BIOME);
    for (var z = -2; z <= 2; z++) for (var x = -2; x <= 2; x++) {
        var chunk = new Proto(new ChunkPos(x, z), empty, level, biomes, null);
        chunk.setStatus(status.CARVERS);
        chunks.add(chunk);
    }
    var region = new (Java.type('net.minecraft.server.level.WorldGenRegion'))(level, chunks, status.FEATURES, 1);
    var previous = World.mcc$enterRegion(region);
    try {
        if (!world.checkChunksExist(-16, 0, -16, 16, 0, 16) || world.checkChunksExist(-17, 0, -16, 15, 0, 16)
                || world.checkChunksExist(16, 0, 32, -16, 0, 0))
            throw Error('vein claimed before the full 3x3 area is available');
    } finally {
        World.mcc$leaveRegion(previous);
    }
    var ore = Java.type('gregtech.api.GregTech_API').sBlockOres1;
    var state = Java.type('dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge').toModern(ore, 2);
    if (level.hasChunkAt(pos)) throw Error('test position must start unloaded');
    if (writes.pendingState(level, pos) == null) {
        writes.block(level, pos, state);
        var tile = writes.tile(level, pos, function () { return ore.createTileEntity(world, 2); },
            function (host) { host.replaceLegacy(writes.standIn(level, pos)); });
        tile.mMetaData = 817;
        tile.mNatural = true;
        print('GregTech ore: queued; save and restart');
        return;
    }
    var restored = writes.standIn(level, pos);
    if (!state.equals(writes.pendingState(level, pos)) || !restored || restored.mMetaData !== 817 || !restored.mNatural)
        throw Error('deferred ore lost its material or natural flag');
    level.getChunkAt(pos);
    writes.applyDuringGeneration(level, pos.getX() >> 4, pos.getZ() >> 4);
    var placed = world.getTileEntity(pos.getX(), pos.getY(), pos.getZ());
    if (!placed || placed.mMetaData !== 817 || !placed.mNatural || writes.standIn(level, pos) != null)
        throw Error('placed ore differs from restored stand-in');
    print('GregTech ore: OK');
})();
