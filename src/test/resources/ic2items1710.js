// Run via legacyconnector.serverDevScript with IC2 Experimental 2.2.828.
(function () {
    var items = Java.type('ic2.core.Ic2Items');
    var Stack = Java.type('legacyconnector.v1_7_10.net.minecraft.item.ItemStack');
    var Tag = Java.type('legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound');
    var checked = 0;
    Java.from(items.class.getFields()).forEach(function (field) {
        if (field.getType() != Stack.class) return;
        var original = items[field.getName()];
        if (!original) return;
        var stack = original.copy(), tag = new Tag();
        stack.writeToNBT(tag);
        var loaded = Stack.loadItemStackFromNBT(tag);
        if (!loaded || loaded.getItem() !== stack.getItem() || loaded.getItemDamage() !== stack.getItemDamage()
                || loaded.mcc$count() !== stack.mcc$count() || !Stack.areItemStackTagsEqual(stack, loaded))
            throw Error('IC2 item changed after reload: ' + field.getName() + ': ' + tag);
        checked++;
    });
    if (!checked) throw Error('No IC2 items registered');
    print('IC2 item round-trips: ' + checked);

    var electric = Java.type('ic2.api.item.ElectricItem').manager;
    var hand = Java.type('net.minecraft.world.entity.EquipmentSlot').MAINHAND;
    var damage = Java.type('net.minecraft.world.entity.ai.attributes.Attributes').ATTACK_DAMAGE;
    var saber = items.nanoSaber.copy();
    electric.charge(saber, 1000, 5, true, false);
    function checkDamage(active, expected) {
        saber.getTagCompound().setBoolean('active', active);
        var modifiers = saber.mcc$modern().getAttributeModifiers(hand).get(damage);
        if (modifiers.size() !== 1 || modifiers.iterator().next().getAmount() !== expected)
            throw Error('Unexpected Nano Saber modifiers: ' + modifiers);
    }
    checkDamage(false, 4);
    checkDamage(true, 20);
    checkDamage(false, 4);
    electric.discharge(saber, 1000, 5, true, false, false);
    checkDamage(true, 4);
    print('IC2 Nano Saber modifiers: OK');
})();
