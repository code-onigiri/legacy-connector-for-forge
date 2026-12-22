// Run via serverDevScript twice on a disposable GT5U 5.09.31 world. Stop the server between runs.
(function () {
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
