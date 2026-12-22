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
})();
