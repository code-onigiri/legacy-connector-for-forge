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

    var modern = Java.type('net.minecraft.world.item.ItemStack');
    var Fluid = Java.type('net.minecraftforge.fluids.FluidStack');
    var fluids = Java.type('net.minecraft.world.level.material.Fluids');
    var action = Java.type('net.minecraftforge.fluids.capability.IFluidHandler$FluidAction');
    var fluidCap = Java.type('net.minecraftforge.common.capabilities.ForgeCapabilities').FLUID_HANDLER_ITEM;
    var sim = action.SIMULATE, run = action.EXECUTE;
    var empty = items.cell.copy().mcc$modern(), fixed = empty.getCapability(fluidCap).orElse(null);
    var water = new Fluid(fluids.WATER, 1000);
    if (!fixed || fixed.fill(new Fluid(fluids.WATER, 999), run) !== 0 || fixed.fill(water, sim) !== 1000
            || !fixed.getFluidInTank(0).isEmpty() || fixed.fill(water, run) !== 1000
            || !Stack.mcc$wrap(fixed.getContainer()).isItemEqual(items.waterCell))
        throw Error('Registered cell did not fill atomically');
    if (!fixed.drain(999, run).isEmpty() || fixed.drain(1000, sim).getAmount() !== 1000
            || !fixed.drain(1000, run).isFluidEqual(water) || !Stack.mcc$wrap(fixed.getContainer()).isItemEqual(items.cell))
        throw Error('Registered cell did not return its empty variant');
    var universal = items.FluidCell.copy().mcc$modern();
    universal.setTag(null);
    var blank = universal.copy(), tank = universal.getCapability(fluidCap).orElse(null);
    var sample = new Fluid(fluids.WATER, 375);
    sample.getOrCreateTag().putInt('batch', 7);
    if (!tank || tank.fill(sample, sim) !== 375 || !tank.getFluidInTank(0).isEmpty() || !modern.matches(universal, blank))
        throw Error('Universal cell simulation changed the stack');
    if (tank.fill(sample, run) !== 375 || !tank.drain(water, run).isEmpty() || !tank.drain(-1, run).isEmpty())
        throw Error('Universal cell accepted a mismatched drain');
    var saved = modern.of(universal.save(new (Java.type('net.minecraft.nbt.CompoundTag'))()));
    var restored = saved.getCapability(fluidCap).orElse(null);
    if (!restored || !restored.drain(125, run).isFluidEqual(sample) || restored.getFluidInTank(0).getAmount() !== 250
            || tank.getFluidInTank(0).getAmount() !== 375)
        throw Error('Universal cell lost fluid tags or shared state after reload');
    print('IC2 Forge fluid cells: OK');

    var registry = Java.type('legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidContainerRegistry');
    var bridge = Java.type('dev.modding.legacyconnector.v1_7_10.bridge.FluidBridge');
    var bottleCount = 0;
    Java.from(registry.getRegisteredFluidContainerData()).forEach(function (data) {
        if (!data.emptyContainer || !data.emptyContainer.isItemEqual(registry.EMPTY_BOTTLE) || data.fluid.amount <= 0) return;
        var bottle = data.emptyContainer.copy().mcc$modern().getCapability(fluidCap).orElse(null);
        var fluid = bridge.toModern(data.fluid);
        if (!bottle || fluid.isEmpty() || bottle.fill(fluid, run) !== data.fluid.amount
                || !Stack.mcc$wrap(bottle.getContainer().copy()).isItemEqual(data.filledContainer))
            throw Error('Bottle fill changed the registered variant: ' + data.filledContainer);
        var filled = bottle.getContainer().copy().getCapability(fluidCap).orElse(null);
        if (!filled || !filled.drain(data.fluid.amount, run).isFluidStackIdentical(fluid)
                || !Stack.mcc$wrap(filled.getContainer()).isItemEqual(registry.EMPTY_BOTTLE))
            throw Error('Bottle did not drain back to glass: ' + data.filledContainer);
        bottleCount++;
    });
    print('Registered bottle round-trips: ' + bottleCount);
    var milkBucket = new modern(Java.type('net.minecraft.world.item.Items').MILK_BUCKET);
    var milk = milkBucket.getCapability(fluidCap).orElse(null);
    var legacyMilk = registry.getFluidForFilledItem(Stack.mcc$wrap(milkBucket));
    if (!milk || !legacyMilk || !milk.getFluidInTank(0).isFluidStackIdentical(bridge.toModern(legacyMilk)))
        throw Error('Legacy milk and the Forge milk bucket disagree');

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
            || !modern.matches(original, battery))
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
