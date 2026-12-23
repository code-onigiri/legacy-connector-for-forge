package legacyconnector.v1_12_2.net.minecraft.entity.monster;

/**
 * 1.10's {@code SkeletonType} (1.11 split the skeleton into entity classes: {@code EntityWitherSkeleton}, {@code EntityStray}).
 * Kept for 1.10.2 mods that read the type; the forward layer maps it from the entity's class (see Redirects1102).
 */
public enum SkeletonType {
    NORMAL(0, "Skeleton"), WITHER(1, "WitherSkeleton"), STRAY(2, "Stray");

    private final int id;
    private final String name;

    SkeletonType(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public static SkeletonType byId(int id) {
        for (SkeletonType t : values()) if (t.id == id) return t;
        return NORMAL;
    }

    public static SkeletonType getByOrdinal(int ordinal) {
        SkeletonType[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : NORMAL;
    }
}
