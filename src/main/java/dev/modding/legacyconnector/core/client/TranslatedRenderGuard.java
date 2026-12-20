package dev.modding.legacyconnector.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import dev.modding.legacyconnector.util.LegacyCallers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A block entity renderer of a translated mod that throws while drawing is left out from then on, instead of ending the game: vanilla turns any
 * exception there into a crash ("Rendering Block Entity"). A renderer of a 1.19.2 mod whose model cache needs a vertex buffer extension the layer's
 * stand-in buffer does not have took the whole client down (pack client run 39). The pose entries the failed renderer pushed are popped, so the frame
 * stays balanced. Renderers of vanilla and of modern mods fail as before.
 *
 * <p>A translated renderer that returns with pose entries still pushed (a push whose pop the translation lost) is balanced the same way and named
 * once: left in place, the frame ended with "Pose stack not empty" (ATM 7 client run). Entity renderers of translated mods go through it too.</p>
 */
public final class TranslatedRenderGuard {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Render");
    private static final Set<Class<?>> FAILED = ConcurrentHashMap.newKeySet();
    private static final Set<Class<?>> CHECKED = ConcurrentHashMap.newKeySet();
    private static final Set<Class<?>> TRANSLATED = ConcurrentHashMap.newKeySet();
    private static final Set<Class<?>> LEAKED = ConcurrentHashMap.newKeySet();

    private TranslatedRenderGuard() {}

    /** Draws through {@code draw} unless the renderer already failed; contains a translated renderer's failure. */
    public static void render(Object renderer, PoseStack pose, Runnable draw) {
        render(renderer, pose, draw, TranslatedRenderGuard::translated);
    }

    static void render(Object renderer, PoseStack pose, Runnable draw, Predicate<Class<?>> translated) {
        Class<?> type = renderer.getClass();
        if (FAILED.contains(type)) return;
        if (!translated.test(type)) {
            draw.run();
            return;
        }
        PoseStack.Pose top = pose.last();
        try {
            draw.run();
            if (pose.last() != top) {
                int popped = 0;
                while (pose.last() != top && !pose.clear()) {
                    pose.popPose();
                    popped++;
                }
                if (LEAKED.add(type)) LOG.warn("Legacy Connector: the renderer {} returned with {} pose entr{} still pushed; popped (logged once)",
                        type.getName(), popped, popped == 1 ? "y" : "ies");
            }
        } catch (RuntimeException | LinkageError e) {
            while (pose.last() != top && !pose.clear()) pose.popPose();
            if (FAILED.add(type)) {
                LOG.error("Legacy Connector: the renderer {} failed and is left out from now on (its blocks draw without it)", type.getName(), e);
            }
        }
    }

    private static boolean translated(Class<?> type) {
        if (CHECKED.add(type) && LegacyCallers.fromTranslatedJar(type)) TRANSLATED.add(type);
        return TRANSLATED.contains(type);
    }

    private static final Set<Object> LEAKED_BY = ConcurrentHashMap.newKeySet();

    /**
     * Pops what was pushed above {@code top} since it was read; {@code source} (an entity type, a renderer class...) is named once. Returns how many
     * entries were popped.
     */
    public static int balance(PoseStack pose, PoseStack.Pose top, Object source) {
        int popped = 0;
        while (pose.last() != top && !pose.clear()) {
            pose.popPose();
            popped++;
        }
        if (popped > 0 && LEAKED_BY.add(source))
            LOG.warn("Legacy Connector: drawing {} left {} pose entr{} pushed (a mod's layer or render listener); popped (logged once)", source, popped,
                    popped == 1 ? "y" : "ies");
        return popped;
    }

    /** Whether the renderer was found leaving pose entries pushed (tests). */
    static boolean leaked(Class<?> type) {
        return LEAKED.contains(type);
    }

    /** Whether the renderer is left out (tests). */
    static boolean failed(Class<?> type) {
        return FAILED.contains(type);
    }
}
