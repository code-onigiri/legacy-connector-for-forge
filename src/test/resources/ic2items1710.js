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

    var energy = Java.type('net.minecraftforge.common.capabilities.ForgeCapabilities').ENERGY;
    var config = Java.type('dev.modding.legacyconnector.core.LegacyConfig');
    var input = config.fePerEuIn(), output = config.fePerEuOut();
    var battery = items.reBattery.copy().mcc$modern();
    battery.setTag(null);
    var original = battery.copy();
    var storage = battery.getCapability(energy).orElse(null);
    if (!storage || storage.canReceive() !== (input > 0) || storage.canExtract() !== (output > 0))
        throw Error('Battery FE capability or configured transfer directions missing');
    if (!input || !output) return;
    if (storage.getEnergyStored() !== 0 || storage.receiveEnergy(input - 1, false) !== 0
            || storage.receiveEnergy(input * 4 + input - 1, true) !== input * 4
            || !Java.type('net.minecraft.world.item.ItemStack').matches(original, battery))
        throw Error('Simulated charge changed an empty battery or reported the wrong transfer');
    if (storage.receiveEnergy(input * 4, false) !== input * 4 || battery.getItem() !== items.chargedReBattery.mcc$modern().getItem()
            || storage.extractEnergy(output * 4, true) !== output * 4 || storage.getEnergyStored() !== config.fePerEu() * 4)
        throw Error('Battery did not switch to its charged variant or lost charge during simulation');
    var copy = battery.copy().getCapability(energy).orElse(null);
    if (storage.extractEnergy(output * 4, false) !== output * 4 || battery.getItem() !== original.getItem()
            || storage.getEnergyStored() !== 0 || copy.getEnergyStored() !== config.fePerEu() * 4)
        throw Error('Battery discharge changed a copy or did not restore the empty variant');
    var cell = items.energyCrystal.copy();
    electric.charge(cell, 1.5, 5, true, false);
    var partial = cell.mcc$modern().getCapability(energy).orElse(null);
    if (partial.extractEnergy(output * 2, false) !== output || partial.extractEnergy(output, false) !== 0
            || electric.getCharge(Stack.mcc$wrap(cell.mcc$modern())) !== 0.5)
        throw Error('Fractional EU was consumed without paying out FE');
    var crystal = Stack.mcc$wrap(cell.mcc$modern());
    var capacity = crystal.getItem().getMaxCharge(crystal);
    electric.charge(crystal, capacity - 2.25, 5, true, false);
    if (partial.receiveEnergy(input * 2, true) !== input || partial.receiveEnergy(input * 2, false) !== input
            || partial.receiveEnergy(input, false) !== 0 || electric.getCharge(crystal) !== capacity - 0.75)
        throw Error('Fractional space accepted unpaid charge');
    print('IC2 Forge Energy: OK');
})();
