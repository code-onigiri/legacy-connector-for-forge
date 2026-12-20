package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/** An advancement trigger of 1.12.2: the hosted version has achievements of its own, which its own code grants. */
public final class RelicBindTrigger {
    public static final RelicBindTrigger INSTANCE = new RelicBindTrigger();

    public void trigger(EntityPlayerMP player, ItemStack relic) {
    }
}
