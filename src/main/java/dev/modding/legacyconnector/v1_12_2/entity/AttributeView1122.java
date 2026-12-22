package dev.modding.legacyconnector.v1_12_2.entity;

import java.util.Collection;
import java.util.UUID;
import legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.AttributeModifier;
import legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.IAttribute;
import legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.IAttributeInstance;

/** A legacy instance over a modern one; modifiers keep their legacy identity by the UUID inside the modern modifier id. */
public final class AttributeView1122 extends legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.ModifiableAttributeInstance {
    private final IAttribute attribute;
    private final net.minecraft.world.entity.ai.attributes.AttributeInstance modern;

    public interface Holder {
        AttributeView1122 legacyconnector$attribute1122(AbstractAttributeMap map, IAttribute attribute);
    }

    public AttributeView1122(AbstractAttributeMap map, IAttribute attribute, net.minecraft.world.entity.ai.attributes.AttributeInstance modern) {
        super(map, attribute);
        this.attribute = attribute;
        this.modern = modern;
    }

    private static net.minecraft.resources.ResourceLocation id(UUID id) {
        return new net.minecraft.resources.ResourceLocation("legacyconnector", "modifier/" + id);
    }

    private static final UUID BASE_ATTACK_DAMAGE = UUID.fromString("CB3F55D3-645C-4F38-A497-9C13A33DB5CF");
    private static final UUID BASE_ATTACK_SPEED = UUID.fromString("FA233E1C-4180-4865-B01B-BCCE9785ACA3");

    /**
     * The legacy UUID a modern modifier id stands for: the id of a legacy modifier ("modifier/uuid", with a "/slot" suffix when it came from an
     * item's attribute modifiers) and the vanilla base attack damage/speed ids the item adapter maps the legacy weapon UUIDs to. Mods compare it
     * (TF2 skips the weapon's own attack speed modifier by UUID: with another id every rocket launcher's fire rate came out negative).
     */
    static UUID uuidOf(net.minecraft.resources.ResourceLocation id) {
        String path = id.getPath();
        if (id.getNamespace().equals("minecraft")) {
            if (path.equals("base_attack_damage")) return BASE_ATTACK_DAMAGE;
            if (path.equals("base_attack_speed")) return BASE_ATTACK_SPEED;
        }
        try {
            if (path.startsWith("modifier/")) return UUID.fromString(path.substring(9, Math.min(path.length(), 9 + 36)));
        } catch (IllegalArgumentException | StringIndexOutOfBoundsException e) {
            // not a legacy id
        }
        return UUID.nameUUIDFromBytes(id.toString().getBytes());
    }

    /**
     * Remembers the modern modifier and whether it is saved: a mod that takes an item's modifier off for one attack and puts it back gave it
     * a second, permanent id, and the weapon's speed penalty stayed on the player.
     */
    private AttributeModifier legacy(net.minecraft.world.entity.ai.attributes.AttributeModifier m) {
        if (m instanceof AttributeModifier.Live live) return live.legacy;
        return new AttributeModifier(m.getId(), m.getName(), m.getAmount(), m.getOperation().ordinal())
                .mcc$readFrom(m, ModernAccess1122.isPermanent(modern, m.getId()));
    }

    /** The applied modern modifier standing for this legacy UUID (own id first, then item-sourced ids), or null. */
    private net.minecraft.world.entity.ai.attributes.AttributeModifier find(UUID id) {
        return id == null ? null : modern.getModifier(id);
    }

    @Override
    protected void flagForUpdate() {
    }

    @Override
    public IAttribute getAttribute() {
        return attribute;
    }

    @Override
    public double getBaseValue() {
        return modern.getBaseValue();
    }

    @Override
    public void setBaseValue(double value) {
        modern.setBaseValue(value);
    }

    @Override
    public Collection<AttributeModifier> getModifiersByOperation(int operation) {
        var op = net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.values()[operation];
        java.util.List<AttributeModifier> out = new java.util.ArrayList<>();
        for (var m : modern.getModifiers()) if (m.getOperation() == op) out.add(legacy(m));
        return out;
    }

    @Override
    public Collection<AttributeModifier> getModifiers() {
        java.util.List<AttributeModifier> out = new java.util.ArrayList<>();
        for (var m : modern.getModifiers()) out.add(legacy(m));
        return out;
    }

    @Override
    public boolean hasModifier(AttributeModifier modifier) {
        return modifier != null && find(modifier.getID()) != null;
    }

    @Override
    public AttributeModifier getModifier(UUID id) {
        var m = find(id);
        return m == null ? null : legacy(m);
    }

    /** 1.12 threw when the modifier was already applied; mods guard with hasModifier, so a repeat is ignored here. */
    @Override
    public void applyModifier(AttributeModifier modifier) {
        if (modifier == null || hasModifier(modifier)) return;
        // a modifier the mod took off that was not its own (the held weapon's attack speed): put the original back, under its own id and as
        // transient as it was, not as a permanent copy that outlives the item (ItemGreatsword removes and re-applies them around a swing)
        var taken = takenOff(modifier.getID());
        if (taken != null && taken.getOperation().ordinal() == modifier.getOperation() && taken.getAmount() == modifier.getAmount()) {
            modern.addTransientModifier(taken);
            return;
        }
        if (modifier.isSaved()) modern.addPermanentModifier(modifier.mcc$modern());
        else modern.addTransientModifier(modifier.mcc$modern());
    }

    @Override
    public void removeModifier(AttributeModifier modifier) {
        if (modifier != null) removeModifier(modifier.getID());
    }

    @Override
    public void removeModifier(UUID id) {
        var m = find(id);
        if (m == null) return;
        modern.removeModifier(m.getId());
        if (!(m instanceof AttributeModifier.Live) && (m.getName() == null || !m.getName().startsWith("legacyconnector:modifier/"))) {
            synchronized (TAKEN) {
                TAKEN.computeIfAbsent(modern, k -> new java.util.HashMap<>()).put(id, m);
            }
        }
    }

    /** Modifiers of other origin the mod removed, per modern instance, kept to be put back by {@link #applyModifier}. */
    private static final java.util.Map<net.minecraft.world.entity.ai.attributes.AttributeInstance, java.util.Map<UUID, net.minecraft.world.entity.ai.attributes.AttributeModifier>> TAKEN =
            new java.util.WeakHashMap<>();

    private net.minecraft.world.entity.ai.attributes.AttributeModifier takenOff(UUID id) {
        synchronized (TAKEN) {
            var map = TAKEN.get(modern);
            return map == null ? null : map.remove(id);
        }
    }

    @Override
    public void removeAllModifiers() {
        modern.removeModifiers();
    }

    @Override
    public double getAttributeValue() {
        return modern.getValue();
    }
}
