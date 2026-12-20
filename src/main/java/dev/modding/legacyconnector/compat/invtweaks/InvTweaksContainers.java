package dev.modding.legacyconnector.compat.invtweaks;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.modding.legacyconnector.core.synth.Synth;

/**
 * Inventory Tweaks' container methods on Minecraft's own containers. Its coremod ({@code ContainerTransformer}) adds
 * {@code invtweaks$showButtons/validInventory/validChest/largeChest/rowSize/slotMap} to {@code Container} and its vanilla subclasses; mod
 * classes get them from the coremod during translation, but Minecraft's classes are the shim here, so the calls ran into the
 * synthesized default (a null slot map: auto-refill failed every tick with "Section not available" in chat, sorting found no sections).
 * The values below are the coremod's own table; the slot maps come from the mod's {@code VanillaSlotMaps}, as the injected methods
 * forwarded there. Isolated and keyed by the mod's method names; remove it once coremod members on shim classes are generic.
 */
public final class InvTweaksContainers {
    private InvTweaksContainers() {}

    /** showButtons, validInventory, validChest, rowSize and the VanillaSlotMaps method (null: the base container's) per vanilla class. */
    private record Info(boolean showButtons, boolean validInventory, boolean validChest, int rowSize, String slotMap) {}

    private static final Info BASE = new Info(false, false, false, 9, "unknownContainerSlots");
    private static final Map<String, Info> VANILLA = Map.ofEntries(
            Map.entry("net.minecraft.inventory.ContainerPlayer", new Info(true, true, false, 9, "containerPlayerSlots")),
            Map.entry("net.minecraft.inventory.ContainerMerchant", new Info(true, true, false, 9, null)),
            Map.entry("net.minecraft.inventory.ContainerRepair", new Info(true, true, false, 9, "containerRepairSlots")),
            Map.entry("net.minecraft.inventory.ContainerHopper", new Info(true, true, false, 9, null)),
            Map.entry("net.minecraft.inventory.ContainerBeacon", new Info(true, true, false, 9, null)),
            Map.entry("net.minecraft.inventory.ContainerBrewingStand", new Info(true, true, false, 9, "containerBrewingSlots")),
            Map.entry("net.minecraft.inventory.ContainerWorkbench", new Info(true, true, false, 9, "containerWorkbenchSlots")),
            Map.entry("net.minecraft.inventory.ContainerEnchantment", new Info(false, true, false, 9, "containerEnchantmentSlots")),
            Map.entry("net.minecraft.inventory.ContainerFurnace", new Info(true, true, false, 9, "containerFurnaceSlots")),
            Map.entry("net.minecraft.inventory.ContainerDispenser", new Info(true, false, true, 3, "containerChestDispenserSlots")),
            Map.entry("net.minecraft.inventory.ContainerChest", new Info(true, false, true, 9, "containerChestDispenserSlots")),
            Map.entry("net.minecraft.inventory.ContainerShulkerBox", new Info(true, false, true, 9, "containerChestDispenserSlots")));
    /** Containers whose buttons and inventory flag the mod decides per instance (VanillaSlotMaps' is-inventory method, then the slot map). */
    private static final Map<String, String[]> DYNAMIC = Map.of(
            "net.minecraft.client.gui.inventory.GuiContainerCreative$ContainerCreative", new String[] {"containerCreativeIsInventory", "containerCreativeSlots"},
            "net.minecraft.inventory.ContainerHorseInventory", new String[] {"containerHorseIsInventory", "containerHorseSlots"});

    private static final String OWNER = "net.minecraft.inventory.Container.";
    private static final Map<String, Method> METHODS = new ConcurrentHashMap<>();
    private static volatile boolean registered;

    public static void register() {
        if (registered || !net.minecraftforge.fml.ModList.get().isLoaded("inventorytweaks")) return;
        registered = true;
        Synth.addInstanceMethod(OWNER + "invtweaks$showButtons", (self, args) -> {
            String[] dynamic = DYNAMIC.get(vanilla(self));
            return dynamic != null ? orNone(call(self, dynamic[0])) : info(self).showButtons;
        });
        Synth.addInstanceMethod(OWNER + "invtweaks$validInventory", (self, args) -> {
            String[] dynamic = DYNAMIC.get(vanilla(self));
            return dynamic != null ? orNone(call(self, dynamic[0])) : info(self).validInventory;
        });
        Synth.addInstanceMethod(OWNER + "invtweaks$validChest", (self, args) -> info(self).validChest);
        Synth.addInstanceMethod(OWNER + "invtweaks$largeChest", (self, args) -> false);
        Synth.addInstanceMethod(OWNER + "invtweaks$rowSize", (self, args) -> info(self).rowSize);
        Synth.addInstanceMethod(OWNER + "invtweaks$slotMap", (self, args) -> {
            String[] dynamic = DYNAMIC.get(vanilla(self));
            String method = dynamic != null ? dynamic[1] : info(self).slotMap;
            Object map = call(self, method != null ? method : BASE.slotMap);
            return orNone(map);
        });
    }

    private static Object orNone(Object value) {
        return value != null ? value : Synth.NONE;
    }

    private static Info info(Object self) {
        return VANILLA.getOrDefault(vanilla(self), BASE);
    }

    /** The legacy name of the nearest shim (Minecraft) class of a container: the class the coremod transformed. */
    private static String vanilla(Object self) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            String name = c.getName();
            if (name.startsWith("legacyconnector.v")) {
                int dot = name.indexOf('.', "legacyconnector.".length());
                return dot < 0 ? name : name.substring(dot + 1);
            }
        }
        return "";
    }

    private static Object call(Object self, String name) throws Throwable {
        Method m = METHODS.computeIfAbsent(name, n -> find(self, n));
        if (m == null || !m.getParameterTypes()[0].isInstance(self)) return null;
        try {
            return m.invoke(null, self);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static Method find(Object self, String name) {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try {
            Class<?> maps = Class.forName("invtweaks.container.VanillaSlotMaps", true, loader != null ? loader : self.getClass().getClassLoader());
            for (Method m : maps.getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 1) return m;
            }
        } catch (ClassNotFoundException | LinkageError e) {
            // not this mod's layout: the synthesized defaults stay
        }
        return null;
    }
}
