package legacyconnector.v1_12_2.net.minecraft.entity.passive;

/**
 * 1.9 and 1.10's {@code HorseType} (1.11 split horses into entity classes). Kept for mods of those versions; the forward layer reads it from the
 * modern entity's type and changes that (see Redirects1102).
 */
public enum HorseType {
    HORSE, DONKEY, MULE, ZOMBIE, SKELETON;

    public int getOrdinal() {
        return ordinal();
    }

    /** The type with that ordinal (the lookup's name in 1.10's mappings). */
    public static HorseType getArmorType(int ordinal) {
        HorseType[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : HORSE;
    }

    public boolean canBeChested() {
        return this == DONKEY || this == MULE;
    }

    public boolean hasMuleEars() {
        return this == DONKEY || this == MULE;
    }

    public boolean isUndead() {
        return this == ZOMBIE || this == SKELETON;
    }

    public boolean canMate() {
        return !isUndead() && this != MULE;
    }

    /** Whether it can wear horse armor. */
    public boolean isHorse() {
        return this == HORSE;
    }
}
