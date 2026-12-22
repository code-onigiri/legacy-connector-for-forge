// Run via legacyconnector.serverDevScript with Thaumcraft 4.2.3.5.
(function () {
    var level = server.overworld();
    var world = Java.type('legacyconnector.v1_7_10.net.minecraft.world.World').mcc$wrap(level);
    var Stack = Java.type('legacyconnector.v1_7_10.net.minecraft.item.ItemStack');
    var Permanent = Java.type('thaumcraft.common.entities.EntityPermanentItem');
    var bridge = Java.type('dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge');
    var Drop = Java.type('net.minecraft.world.entity.item.ItemEntity');
    var Tag = Java.type('net.minecraft.nbt.CompoundTag');
    var tablet = new Stack(Java.type('thaumcraft.common.config.ConfigItems').itemEldritchObject, 1, 2);
    // The lock consumes the tablet before the repair event scans every inventory slot twice.
    var consumed = [];
    for (var i = 0; i < 80; i++) {
        var current = tablet.mcc$modern().copy();
        Stack.mcc$wrap(current).mcc$setCount(0);
        consumed.push(current);
    }
    consumed.forEach(function (current) {
        var view = Stack.mcc$wrap(current);
        if (!view || view.mcc$count() !== 0 || view.getItemDamage() !== 2)
            throw Error('Consumed tablet lost its legacy view during an inventory scan');
    });
    if (Stack.mcc$wrap(Java.type('net.minecraft.world.item.ItemStack').EMPTY) !== null)
        throw Error('An empty inventory slot must remain null');
    var key = new Permanent(world, 0.5, 250, 0.5, tablet);
    var item = key.mcc$item();
    item.setDeltaMovement(0, 0, 0);
    if (!world.spawnEntityInWorld(key)) throw Error('Could not spawn Runed Tablet');
    try {
        key.mcc$set$age(5994);
        item.tick();
        if (item.isRemoved() || item.getAge() !== 0 || Math.abs(item.getY() - 250) > 0.001)
            throw Error('Runed Tablet did not float and renew its age');
        var saved = item.saveWithoutId(new Tag());
    } finally {
        item.discard();
    }
    var restored = new Drop(Java.type('net.minecraft.world.entity.EntityType').ITEM, level);
    restored.load(saved);
    var view = bridge.wrap(restored);
    if (!(view instanceof Permanent) || view.getEntityItem().getItemDamage() !== 2) throw Error('Lost the tablet on reload');
    view.mcc$set$age(5994);
    restored.tick();
    restored.tick();
    if (restored.getAge() !== 1 || restored.isRemoved()) throw Error('Reloaded drop must run exactly one vanilla tick per update');
    if (restored.hurt(level.damageSources().explosion(null, null), 10) || restored.isRemoved())
        throw Error('Tablet lost explosion immunity');
    restored.hurt(level.damageSources().generic(), 10);
    if (!restored.isRemoved()) throw Error('Non-explosion damage must reach the vanilla drop');
    var plain = new Drop(level, 0.5, 250, 0.5, tablet.mcc$modern().copy());
    bridge.wrap(plain).mcc$set$age(5999);
    plain.tick();
    if (!plain.isRemoved()) throw Error('A normal drop of the same item must still expire');
    print('Thaumcraft Runed Tablet: float, age, reload, damage and vanilla expiry OK');
})();
