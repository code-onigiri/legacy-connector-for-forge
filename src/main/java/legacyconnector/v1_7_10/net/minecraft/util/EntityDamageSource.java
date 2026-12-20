package legacyconnector.v1_7_10.net.minecraft.util;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;

public class EntityDamageSource extends DamageSource {
    protected Entity damageSourceEntity;

    public EntityDamageSource(String type, Entity source) {
        super(type);
        this.damageSourceEntity = source;
        dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld.damageSource(this, type, source); // 1.7.10 coremods hooked the end of the constructor
    }

    @Override
    public Entity getEntity() {
        return damageSourceEntity;
    }

    /** "death.attack.&lt;type&gt;" naming the victim and the attacker (1.7.10 also named a renamed held item with the ".item" variant). */
    @Override
    public IChatComponent getDeathMessage(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase victim) {
        Entity attacker = getEntity();
        String key = "death.attack." + damageType;
        if (attacker == null) return super.getDeathMessage(victim);
        return new ChatComponentTranslation(key, victim.getFormattedCommandSenderName(), attacker.getFormattedCommandSenderName());
    }
}
