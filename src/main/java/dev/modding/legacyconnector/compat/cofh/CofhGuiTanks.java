package dev.modding.legacyconnector.compat.cofh;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraftforge.fluids.FluidStack;
import dev.modding.legacyconnector.v1_7_10.bridge.FluidBridge;

/**
 * The fluid gauges of a CoFH GUI ({@code cofh.lib.gui.GuiBase} with {@code ElementFluidTank} elements: every Thermal machine, tank and cell). Legacy
 * NEI never looked inside those; JEI wants the ingredient under the mouse to answer uses and recipes, and a screen of this kind lists its
 * gauges as elements with a position, a size and a tank, which this reads by reflection (the classes belong to the mod, not to the layer).
 */
public final class CofhGuiTanks {
    private CofhGuiTanks() {}

    /** A gauge: its rectangle relative to the GUI's corner and what it holds. */
    public record Gauge(int x, int y, int width, int height, FluidStack fluid) {}

    private record Access(Class<?> gui, Class<?> tank, Field elements, Field posX, Field posY, Field sizeX, Field sizeY, Field tankField) {}

    private static final Map<ClassLoader, Object> ACCESS = new ConcurrentHashMap<>();
    private static final Object NONE = new Object();

    private static Access access(Object legacyGui) {
        ClassLoader loader = legacyGui.getClass().getClassLoader();
        if (loader == null) return null;
        Object known = ACCESS.get(loader);
        if (known == null) {
            Object built = NONE;
            try {
                Class<?> gui = Class.forName("cofh.lib.gui.GuiBase", false, loader);
                Class<?> base = Class.forName("cofh.lib.gui.element.ElementBase", false, loader);
                Class<?> tank = Class.forName("cofh.lib.gui.element.ElementFluidTank", false, loader);
                built = new Access(gui, tank, field(gui, "elements"), field(base, "posX"), field(base, "posY"), field(base, "sizeX"), field(base, "sizeY"),
                        field(tank, "tank"));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                // not a CoFH install
            }
            ACCESS.put(loader, built);
            known = built;
        }
        return known instanceof Access a && a.gui().isInstance(legacyGui) ? a : null;
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                // look in the superclass
            }
        }
        throw new NoSuchFieldException(name);
    }

    /** The gauges of this screen that hold a fluid (empty ones answer nothing). */
    public static List<Gauge> gauges(GuiContainer gui) {
        List<Gauge> out = new ArrayList<>();
        Access a = gui == null ? null : access(gui);
        if (a == null) return out;
        try {
            for (Object element : (Iterable<?>) a.elements().get(gui)) {
                if (!a.tank().isInstance(element)) continue;
                Object tank = a.tankField().get(element);
                if (tank == null) continue;
                Object stack = tank.getClass().getMethod("getFluid").invoke(tank);
                if (!(stack instanceof legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack legacy) || legacy.getFluid() == null) continue;
                FluidStack modern = FluidBridge.toModern(legacy);
                if (modern == null || modern.isEmpty()) continue;
                out.add(new Gauge(a.posX().getInt(element), a.posY().getInt(element), a.sizeX().getInt(element), a.sizeY().getInt(element), modern));
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            // a gauge that cannot be read is not clickable
        }
        return out;
    }
}
