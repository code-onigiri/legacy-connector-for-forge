package dev.modding.legacyconnector.v1_12_2;

import java.lang.reflect.Method;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.Mod;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.SideOnly;
import dev.modding.legacyconnector.core.LifecycleHandlers;

/** The methods of a mod that get its lifecycle events. */
final class LifecycleHandlers1122 {
    private LifecycleHandlers1122() {}

    /** The mod's own handlers ({@link LifecycleHandlers}); the 1.8.9 to 1.11.2 mods, hosted as 1.12.2, take this path too. */
    static List<Method> of(Class<?> cls, boolean client) {
        return LifecycleHandlers.of(cls, m -> {
            // FML's SideTransformer removes methods of the other physical side before dispatch (a @SideOnly(CLIENT) initClient does not exist on a server)
            SideOnly side = m.getAnnotation(SideOnly.class);
            if (side != null && side.value() != (client ? Side.CLIENT : Side.SERVER)) return false;
            return m.isAnnotationPresent(Mod.EventHandler.class);
        });
    }
}
