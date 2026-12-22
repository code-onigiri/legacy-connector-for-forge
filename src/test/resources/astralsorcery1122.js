// Run via legacyconnector.serverDevScript with Astral Sorcery 1.10.27 in a loaded overworld.
(function () {
    var bridge = 'dev.modding.legacyconnector.v1_12_2.bridge.';
    var level = server.overworld(), world = Java.type(bridge + 'WorldBridge1122').wrap(level);
    var Pos = Java.type('legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos');
    var pos = level.getSharedSpawnPos(), here = Pos.mcc$of(pos);
    var worker = new (Java.type('java.util.concurrent.FutureTask'))(function () {
        var chunks = world.getChunkProvider(), x = here.getX() >> 4, z = here.getZ() >> 4;
        return world.isBlockLoaded(here) && world.isAreaLoaded(here, 0) && chunks.chunkExists(x, z)
            && chunks.getLoadedChunk(x, z) != null && !chunks.chunkExists(1800000, 1800000);
    });
    new (Java.type('java.lang.Thread'))(worker).start();
    if (!worker.get(3, Java.type('java.util.concurrent.TimeUnit').SECONDS)) throw Error('worker cannot see loaded chunks');

    var Listener = Java.extend(Java.type('legacyconnector.v1_12_2.net.minecraft.world.IWorldEventListener'));
    var events = [];
    var listener = new Listener({notifyBlockUpdate: function (w, at, before, after, flags) {
        if (w === world && at.equals(here)) events.push(flags);
    }});
    world.addEventListener(listener);
    try {
        var state = level.getBlockState(pos);
        level.sendBlockUpdated(pos, state, state, 2);
        var legacy = world.getBlockState(here);
        world.notifyBlockUpdate(here, legacy, legacy, 3);
        if (events.join(',') !== '2,3') throw Error('missing or duplicate block updates: ' + events);
    } finally {
        world.removeEventListener(listener);
    }

    var endpoints = Java.type('hellfirepvp.astralsorcery.common.data.SyncDataHolder').getDataServer('StarlightNetworkEndpoints');
    if (endpoints.doesPositionReceiveStarlightServer(world, here)) throw Error('test requires an unlit spawn');
    var player = Java.type('net.minecraftforge.common.util.FakePlayerFactory').getMinecraft(level);
    var legacyPlayer = Java.type(bridge + 'EntityBridge1122').wrap(player);
    var reach = legacyPlayer.getEntityAttribute(Java.type('legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer').REACH_DISTANCE);
    var modernReach = player.getAttribute(Java.type('net.minecraftforge.common.ForgeMod').BLOCK_REACH.get());
    var Modifier = Java.type('legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.AttributeModifier');
    var bonus = 1, Dynamic = Java.extend(Modifier, {getAmount: function () { return bonus; }});
    var perk = new Dynamic('Reach test', 0, 0).setSaved(false);
    var base = modernReach.getBaseValue(), before = modernReach.getValue();
    reach.applyModifier(perk);
    try {
        if (modernReach.getValue() !== before + 1 || reach.getModifier(perk.getID()) !== perk)
            throw Error('Missing live reach modifier');
        bonus = 2;
        reach.setBaseValue(base + 1);
        reach.setBaseValue(base);
        if (modernReach.getValue() !== before + 2) throw Error('Stale perk amount');
    } finally {
        reach.setBaseValue(base);
        reach.removeModifier(perk.getID());
    }
    if (modernReach.getValue() !== before) throw Error('Perk remained after removal');
    var Menu = Java.type('net.minecraft.world.inventory.CraftingMenu'), Access = Java.type('net.minecraft.world.inventory.ContainerLevelAccess');
    var Stack = Java.type('net.minecraft.world.item.ItemStack'), Items = Java.type('net.minecraft.world.item.Items');
    var marble = Java.type('net.minecraft.core.registries.BuiltInRegistries').ITEM;
    var Id = Java.type('net.minecraft.resources.ResourceLocation');
    function craft(at) {
        var menu = new Menu(1, player.getInventory(), Access.create(level, at));
        var white = marble.get(new Id('astralsorcery:blockmarble')), black = marble.get(new Id('astralsorcery:blockblackmarble'));
        [white, black, white, white, Items.CRAFTING_TABLE, white, white, null, white].forEach(function (item, i) {
            if (item) menu.getSlot(i + 1).set(new Stack(item));
        });
        return menu.getSlot(0).getItem();
    }
    try {
        endpoints.updateNewEndpoint(0, here);
        if (!craft(pos.east()).isEmpty()) throw Error('unlit table accepted the altar recipe');
        var result = craft(pos);
        if (result.getCount() !== 1 || String(marble.getKey(result.getItem())) !== 'astralsorcery:blockaltar')
            throw Error('lit workbench produced ' + result);
    } finally {
        endpoints.removeEndpoints(0, Java.type('java.util.Collections').singletonList(here));
    }
    if (!craft(pos).isEmpty()) throw Error('removed light endpoint still matches');
    print('Astral Sorcery: OK');
})();
