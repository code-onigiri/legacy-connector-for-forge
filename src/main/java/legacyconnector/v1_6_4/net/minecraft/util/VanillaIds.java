package legacyconnector.v1_6_4.net.minecraft.util;

import java.util.List;

public final class VanillaIds {
    public record Entry(int id, String name) {}
    private static final VanillaIds INSTANCE = new VanillaIds();
    public final List<Entry> biomes = List.of();
    public final List<Entry> blocks = List.of();
    public final List<Entry> items = List.of();
    private VanillaIds() {}
    public static VanillaIds get() { return INSTANCE; }
}
