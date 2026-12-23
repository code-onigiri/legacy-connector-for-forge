package legacyconnector.v1_12_2.net.minecraft.entity.monster;

/**
 * 1.10's {@code ZombieType} (1.11 split zombies into {@code EntityHusk} and {@code EntityZombieVillager}). Kept for 1.10.2 mods that read the type;
 * the forward layer maps it from the entity's class (see Redirects1102).
 */
public enum ZombieType {
    NORMAL(0, "Zombie", false, 0), VILLAGER_FARMER(1, "Villager Farmer", true, 0), VILLAGER_LIBRARIAN(2, "Villager Librarian", true, 1),
    VILLAGER_PRIEST(3, "Villager Priest", true, 2), VILLAGER_SMITH(4, "Villager Smith", true, 3), VILLAGER_BUTCHER(5, "Villager Butcher", true, 4),
    HUSK(6, "Husk", false, 0);

    private final int id;
    private final String name;
    private final boolean villager;
    private final int profession;

    ZombieType(int id, String name, boolean villager, int profession) {
        this.id = id;
        this.name = name;
        this.villager = villager;
        this.profession = profession;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public boolean isVillager() {
        return villager;
    }

    public int getVillagerCareer() {
        return profession;
    }

    public static ZombieType byId(int id) {
        for (ZombieType t : values()) if (t.id == id) return t;
        return NORMAL;
    }

    public static ZombieType ofProfession(int profession) {
        for (ZombieType t : values()) if (t.villager && t.profession == profession) return t;
        return VILLAGER_FARMER;
    }

    public static ZombieType getByOrdinal(int ordinal) {
        ZombieType[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : NORMAL;
    }
}
