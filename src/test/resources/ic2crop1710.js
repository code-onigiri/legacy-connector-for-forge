// Run via legacyconnector.serverDevScript with IC2 Experimental 2.2.828.
(function () {
    var items = Java.type('ic2.core.Ic2Items');
    var crop = items.crop.mcc$modern().getItem().getBlock().defaultBlockState();
    var machine = items.macerator.mcc$modern().getItem().getBlock().defaultBlockState();
    if (crop.isSolid() || !machine.isSolid()) throw Error('legacy solidity does not distinguish crop sticks from machinery');
    print('IC2 crop solidity: OK');
})();
