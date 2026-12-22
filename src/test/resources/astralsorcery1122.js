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
    var armor = player.getAttribute(Java.type('net.minecraft.world.entity.ai.attributes.Attributes').ARMOR);
    var initialArmor = armor.getValue();
    legacyPlayer.getAttributeMap();
    if (armor.getValue() !== initialArmor) throw Error('First legacy attribute lookup changed cached native armor');
    var reach = legacyPlayer.getEntityAttribute(Java.type('legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer').REACH_DISTANCE);
    var modernReach = player.getAttribute(Java.type('net.minecraftforge.common.ForgeMod').BLOCK_REACH.get());
    var AttributeEvent = Java.type('hellfirepvp.astralsorcery.common.event.AttributeEvent$PostProcessVanilla');
    if (new AttributeEvent(reach, reach.getAttributeValue()).getPlayer() !== legacyPlayer)
        throw Error('Attribute event lost its player');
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
    var Speed = Java.type('net.minecraftforge.event.entity.player.PlayerEvent$BreakSpeed');
    var speed = new Speed(player, Java.type('net.minecraft.world.level.block.Blocks').STONE.defaultBlockState(), 8, pos);
    speed.setNewSpeed(11);
    Java.type('net.minecraftforge.common.MinecraftForge').EVENT_BUS.post(speed);
    if (speed.getNewSpeed() !== 11 || speed.getOriginalSpeed() !== 8) throw Error('Lost a prior break speed modifier');
    var stacks = Java.type(bridge + 'Stacks1122');
    var blocks = Java.type('net.minecraft.world.level.block.Blocks');
    function checkTool(block, tool, tier) {
        var state = Java.type(bridge + 'StatesBridge1122').toLegacy(block.defaultBlockState());
        if (!state.getBlock().isToolEffective(tool, state) || state.getBlock().getHarvestLevel(state) !== tier)
            throw Error('Wrong harvest tool or tier: ' + block);
    }
    checkTool(blocks.STONE, 'pickaxe', 0);
    checkTool(blocks.IRON_ORE, 'pickaxe', 1);
    checkTool(blocks.DIAMOND_ORE, 'pickaxe', 2);
    checkTool(blocks.OBSIDIAN, 'pickaxe', 3);
    checkTool(blocks.OAK_LOG, 'axe', 0);
    checkTool(blocks.DIRT, 'shovel', 0);
    var sword = new Stack(Items.DIAMOND_SWORD);
    var sweep = Java.type('net.minecraft.world.item.enchantment.Enchantments').SWEEPING_EDGE;
    sword.enchant(sweep, 3);
    var helper = Java.type('legacyconnector.v1_12_2.net.minecraft.enchantment.EnchantmentHelper');
    var hand = Java.type('net.minecraft.world.InteractionHand').MAIN_HAND, held = player.getMainHandItem();
    try {
        player.setItemInHand(hand, stacks.toModern(stacks.fromModern(sword)));
        if (helper.getSweepingDamageRatio(legacyPlayer) !== 0.75) throw Error('Missing Sweeping Edge III');
    } finally {
        player.setItemInHand(hand, held);
    }
    var amulet = Java.type('hellfirepvp.astralsorcery.common.enchantment.amulet.AmuletHolderCapability').CAPABILITY_AMULET_HOLDER;
    var pick = new Stack(Items.DIAMOND_PICKAXE);
    var owner = stacks.view(pick).getCapability(amulet, null);
    owner.setHolderUUID(player.getUUID());
    var duplicate = pick.copy().copy();
    owner.setHolderUUID(null);
    var copiedOwner = stacks.view(duplicate).getCapability(amulet, null);
    if (!player.getUUID().equals(copiedOwner.getHolderUUID()) || owner.getHolderUUID() !== null)
        throw Error('Harvest tool copy lost or shared its equipment capability');
    if (duplicate.hasTag() && duplicate.getTag().contains('ForgeCaps')) throw Error('Capability leaked into tool tags');
    var plate = new Stack(Items.IRON_CHESTPLATE);
    plate.setDamageValue(80);
    plate.getOrCreateTag().putString('owner', 'test');
    var gear = stacks.fromModern(plate);
    [79, 0, 6].forEach(function (wear) {
        gear.setItemDamage(wear);
        var restored = stacks.toModern(gear);
        if (restored.getDamageValue() !== wear || restored.getTag().getString('owner') !== 'test')
            throw Error('Armor wear was overwritten by stale damage data: ' + wear);
    });
    // Magnet drops use an unspawned EntityItem. A partial pickup must leave only the remainder for spawning.
    var inv = player.getInventory(), saved = Java.from(inv.items.toArray());
    var EntityItem = Java.type('legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem');
    var loot = stacks.fromModern(new Stack(Items.DIAMOND, 3));
    var drop = new EntityItem(world, 0, 250, 0, loot);
    try {
        for (var slot = 0; slot < saved.length; slot++) inv.setItem(slot, new Stack(Items.STONE, 64));
        inv.setItem(0, new Stack(Items.DIAMOND, 63));
        drop.setDefaultPickupDelay();
        drop.onCollideWithPlayer(legacyPlayer);
        if (inv.getItem(0).getCount() !== 63) throw Error('Pickup delay ignored');
        drop.setNoPickupDelay();
        drop.onCollideWithPlayer(legacyPlayer);
        if (inv.getItem(0).getCount() !== 64 || loot.getCount() !== 2 || drop.mcc$entity.isRemoved())
            throw Error('Incorrect remainder after partial pickup');
        inv.setItem(1, Stack.EMPTY);
        drop.onCollideWithPlayer(legacyPlayer);
        drop.onCollideWithPlayer(legacyPlayer);
        if (!drop.mcc$entity.isRemoved() || inv.getItem(1).getCount() !== 2)
            throw Error('Item was lost or collected more than once');
    } finally {
        saved.forEach(function (s, i) { inv.setItem(i, s); });
    }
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
    var id = new (Java.type('net.minecraft.resources.ResourceLocation'))('astralsorcery:astralsorcery.liquidstarlight');
    var starlight = Java.type('net.minecraft.core.registries.BuiltInRegistries').FLUID.get(id);
    var bucket = new (Java.type('net.minecraft.world.item.ItemStack'))(starlight.getBucket());
    var util = Java.type('net.minecraftforge.fluids.FluidUtil');
    var tank = new (Java.type('net.minecraftforge.fluids.capability.templates.FluidTank'))(1000);
    var contents = util.getFluidContained(bucket).orElse(null);
    if (!contents || contents.getFluid() !== starlight || contents.getAmount() !== 1000)
        throw Error('Missing Forge liquid starlight bucket');
    if (util.tryEmptyContainer(bucket, tank, 999, null, true).isSuccess()
            || !util.tryEmptyContainer(bucket, tank, 1000, null, false).isSuccess() || tank.getFluidAmount() !== 0)
        throw Error('Partial or simulated transfer changed the starlight tank');
    var drained = util.tryEmptyContainer(bucket, tank, 1000, null, true);
    if (!drained.isSuccess() || drained.getResult().getItem() !== Java.type('net.minecraft.world.item.Items').BUCKET
            || !tank.getFluid().isFluidStackIdentical(contents))
        throw Error('Starlight bucket did not empty into the Forge tank');
    var refilled = util.tryFillContainer(drained.getResult(), tank, 1000, null, true);
    if (!refilled.isSuccess() || refilled.getResult().getItem() !== bucket.getItem() || tank.getFluidAmount() !== 0)
        throw Error('Starlight bucket did not refill');
    print('Astral Sorcery: OK');
})();
