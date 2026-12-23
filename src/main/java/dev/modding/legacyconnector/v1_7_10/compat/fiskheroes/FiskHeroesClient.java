package dev.modding.legacyconnector.v1_7_10.compat.fiskheroes;

import java.lang.reflect.Method;
import dev.modding.legacyconnector.core.LegacyModRecord;
import dev.modding.legacyconnector.core.LegacyMods;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MOD-SPECIFIC COMPAT (mod id "fiskheroes"), client half of {@link FiskHeroesHooks}: the client hooks Fisk's coremod put into
 * Minecraft's renderer and input code ({@code ASMHooksClient}), called from the closest modern event or mixin:
 * <ul>
 * <li>{@code applyPlayerRenderTranslation}: a shrunk or grown hero's model is scaled by their size (Pehkui model scale, set by {@code Entity.setSize}); the
 * hitbox follows through {@code Entity.setSize} ({@code EntitySizes1710}).</li>
 * <li>{@code orientCameraPre}: flight roll, recoil and camera shake, wall crawling and web rappel flips, through the generic coremod place
 * {@code CoremodSites.Client.CAMERA_START} ({@code CoremodClientSites.onCameraAngles}; a handler of its own here called the hook a second time and
 * doubled every turn).</li>
 * <li>{@code renderFirstPersonArm}/{@code renderFirstPersonArmPost}: the suit's own first-person arms, through the generic coremod places of
 * {@code RenderPlayer.renderFirstPersonArm} ({@code CoremodClientSites.onRenderArm}; a handler of its own here called the same hooks a second time, #151).</li>
 * <li>{@code disableLeftClick}/{@code disableBlockDestruction}: shield blocking and left-click abilities do not attack or break blocks
 * ({@code mixin/MinecraftAttackMixin}, {@code mixin/MultiPlayerGameModeMixin}).</li>
 * </ul>
 * Not wired: the off-hand item rendering ({@code SHRenderHooks.renderItemInFirstPerson}), night vision overrides, light level tweaks for
 * intangible heroes, inventory preview scale. Every hook is guarded: after a few failures it switches itself off. A no-op without the mod.
 */
public final class FiskHeroesClient {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/FiskHeroes");

    private static volatile boolean resolved;
    private static volatile boolean absent;
    private static int failures;
    private static Method disableLeftClick;
    private static Method disableBlockDestruction;

    private FiskHeroesClient() {}

    private static boolean ready() {
        if (resolved) return !absent;
        LegacyModRecord rec = LegacyMods.byLegacyId("fiskheroes");
        if (rec == null) {
            absent = true;
            resolved = true;
            return false;
        }
        if (rec.mainClass == null) return false;
        synchronized (FiskHeroesClient.class) {
            if (resolved) return !absent;
            try {
                ClassLoader loader = rec.mainClass.getClassLoader();
                Class<?> client = Class.forName("com.fiskmods.heroes.asm.ASMHooksClient", true, loader);
                disableLeftClick = client.getMethod("disableLeftClick");
                disableBlockDestruction = client.getMethod("disableBlockDestruction");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                LOG.warn("Fisk's Heroes' client hooks are not available: {}", e.toString());
                absent = true;
            }
            resolved = true;
            return !absent;
        }
    }

    private static boolean enabled() {
        return failures < 6 && ready();
    }

    private static void failed(String what, Throwable t) {
        Throwable cause = t instanceof java.lang.reflect.InvocationTargetException && t.getCause() != null ? t.getCause() : t;
        if (failures++ < 3) LOG.warn("Fisk's Heroes' {} hook failed{}", what, failures >= 3 ? " (switching the client hooks off after more failures)" : "", cause);
    }

    // ------------------------------------------------------------------ input

    /** {@code ASMHooksClient.disableLeftClick}: the attack and the continued block breaking are skipped. */
    public static boolean disableLeftClick() {
        if (resolved && absent) return false;
        if (!enabled()) return false;
        try {
            return (boolean) disableLeftClick.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            failed("left click", ex);
            return false;
        }
    }

    /** {@code ASMHooksClient.disableBlockDestruction}: creative-mode block breaking is skipped while a weapon or ability is out. */
    public static boolean disableBlockDestruction() {
        if (resolved && absent) return false;
        if (!enabled()) return false;
        try {
            return (boolean) disableBlockDestruction.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            failed("block destruction", ex);
            return false;
        }
    }
}
