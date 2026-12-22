// Run via serverDevScript in an integrated Logistics Pipes 0.10.0.77 world.
(function () {
    var LP = Java.type('logisticspipes.LogisticsPipes');
    var Stack = Java.type('legacyconnector.v1_7_10.net.minecraft.item.ItemStack');
    var Config = Java.type('logisticspipes.hud.HUDConfig');
    var glasses = new Stack(LP.LogisticsHUDArmor, 1, 0);
    var config = new Config(glasses);
    if (!config.isHUDProvider() || !config.isHUDCrafting() || !config.isHUDSatellite() || !config.isHUDPowerLevel())
        throw Error('Fresh HUD glasses did not initialize their overlays');
    config.setHUDProvider(false);
    var saved = new Config(Stack.mcc$wrap(Stack.mcc$toModern(glasses).copy()));
    if (saved.isHUDProvider() || !saved.isHUDCrafting()) throw Error('HUD settings lost on stack copy');
    print('Logistics Pipes HUD defaults and settings: OK');
    var Identifier = Java.type('logisticspipes.utils.item.ItemIdentifier');
    var Items = Java.type('net.minecraft.world.item.Items');
    var Modern = Java.type('net.minecraft.world.item.ItemStack');
    [Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.BIRCH_LOG].forEach(function (item) {
        var original = new Modern(item);
        var id = Identifier.get(Stack.mcc$wrap(original));
        var probe = id.unsafeMakeNormalStack(0);
        var expected = original.getHoverName().getString();
        if (id.getFriendlyName() != expected || probe.getDisplayName() != expected || probe.mcc$count() !== 0)
            throw Error('Incorrect zero-count order name for ' + item + ': ' + id.getFriendlyName());
    });
    print('Logistics Pipes order names: OK');
})();
