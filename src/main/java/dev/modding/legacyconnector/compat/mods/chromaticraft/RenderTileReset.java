package dev.modding.legacyconnector.compat.mods.chromaticraft;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;

/**
 * ChromatiCraft (1.7.10) compat, keyed by its mod id. Its machine items are drawn (and their tooltips built) through one shared render tile
 * per machine ({@code ChromaTiles.renderInstance}), which a stack loads its data into ({@code NBTTile.setDataFromItemStackTag}) only when it has
 * NBT. A stack without NBT showed whatever the last tagged stack left there: the picked stack of a placed aspect jar (Jade draws it every frame
 * while the jar is looked at) filled every empty jar in the inventory with that jar's aspects. Before such a stack is drawn, the render tile
 * loads an empty tag, which is what a fresh machine holds. Remove when the mod resets its render tile itself.
 */
public final class RenderTileReset {
    private static final String MOD_ID = "ChromatiCraft";
    private static final String PLACER = "Reika.ChromatiCraft.Items.ItemChromaPlacer";

    private RenderTileReset() {}

    /** Resolved once per placer class (one class loader). */
    private record Access(Class<?> placer, Field teList, Field renderInstance, Method setData) {}

    private static volatile Access access;
    private static volatile boolean unavailable;

    /** Installed before the legacy mods are known: the hook only acts on the mod's placer items ({@value #MOD_ID}'s {@code ItemChromaPlacer}). */
    public static void install() {
        dev.modding.legacyconnector.v1_7_10.client.ItemDrawHooks.register(RenderTileReset::beforeDraw);
    }

    private static void beforeDraw(ItemStack stack) {
        if (unavailable || stack.hasTagCompound() || stack.getItem() == null) return;
        Class<?> itemClass = stack.getItem().getClass();
        if (!itemClass.getName().equals(PLACER)) return;
        Access a = access(itemClass);
        if (a == null) return;
        try {
            Object[] tiles = (Object[]) a.teList.get(null);
            int meta = stack.getItemDamage();
            if (tiles == null || meta < 0 || meta >= tiles.length || tiles[meta] == null) return;
            Object tile = a.renderInstance.get(tiles[meta]);
            if (tile == null || !a.setData.getDeclaringClass().isInstance(tile)) return;
            ItemStack fresh = stack.copy();
            fresh.setTagCompound(new NBTTagCompound());
            a.setData.invoke(tile, fresh);
        } catch (ReflectiveOperationException e) {
            // a tile that cannot load an empty tag keeps what it shows
        }
    }

    private static Access access(Class<?> placer) {
        Access a = access;
        if (a != null && a.placer == placer) return a;
        try {
            ClassLoader loader = placer.getClassLoader();
            Class<?> tiles = Class.forName("Reika.ChromatiCraft.Registry.ChromaTiles", false, loader);
            Field teList = tiles.getDeclaredField("TEList");
            teList.setAccessible(true);
            Field render = tiles.getDeclaredField("renderInstance");
            render.setAccessible(true);
            Class<?> nbtTile = Class.forName("Reika.ChromatiCraft.Auxiliary.Interfaces.NBTTile", false, loader);
            Method setData = nbtTile.getMethod("setDataFromItemStackTag", ItemStack.class);
            a = new Access(placer, teList, render, setData);
            access = a;
            return a;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            unavailable = true;
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/ChromatiCraft").warn("Render tile reset unavailable: {}", e.toString());
            return null;
        }
    }
}
