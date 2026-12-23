package dev.modding.legacyconnector.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.culling.Frustum;

/**
 * PACK COMPAT (Sodium 0.8, checked against 0.8.15; mod id "sodium"; not legacy code): a second world view
 * ({@link dev.modding.legacyconnector.client.SecondWorldView#renderWorld}) under Sodium. Sodium draws terrain and block entities from its own
 * render lists ({@code RenderSectionManager.renderLists}), which it builds in {@code LevelRenderer.setupRender}; the second view skips that call
 * so the main view's state stays put, and Sodium would draw the main camera's sections from the second camera. {@link #begin} builds Sodium's
 * lists for the second camera (its own section search over the second view's frustum, {@code update} + {@code finalizeRenderLists}) and submits
 * the rebuilds that view needs ({@code updateChunks}); the returned action marks Sodium's graph dirty, so the next main frame searches again
 * from the main camera and replaces this view's lists (putting the old fields back left the main view blank in a client run with the
 * performance mods). Sodium is reached reflectively (Legacy Connector does not depend on it). Without Sodium, or when its members are not where
 * 0.8 has them, {@link #begin} returns null and nothing changes.
 */
public final class SodiumSecondView {
    private static final String RENDERER = "net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer";
    private static final String MANAGER = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager";
    private static final String VIEWPORT = "net.caffeinemc.mods.sodium.client.render.viewport.Viewport";

    private static volatile boolean resolved;
    private static Method instanceNullable, createViewport, update, finalizeLists, updateChunks, markGraphDirty, needsUpdate, sectionAt;
    private static Field manager;
    private static boolean failureLogged;
    /** Sodium's chunk tracker of a level and its call for a chunk that arrived; {@code HAS_BLOCK_DATA} is its flag for the blocks (2 is the light). */
    private static Method trackerOf, chunkAdded;
    private static boolean trackerResolved;
    private static final int HAS_BLOCK_DATA = 1;

    private SodiumSecondView() {}

    /**
     * Sodium's render lists for {@code camera} seen through {@code frustum}, for the frame drawn next. Returns the action that restores the
     * main view's lists, or null when Sodium is not installed or could not be prepared (then the frame draws Sodium's main lists).
     */
    public static Runnable begin(Camera camera, Frustum frustum) {
        if (!resolved) resolve();
        if (instanceNullable == null || camera == null || frustum == null) return null;
        try {
            Object renderer = instanceNullable.invoke(null);
            if (renderer == null) return null;
            Object rsm = manager.get(renderer);
            if (rsm == null) return null;
            Method viewportOf = createViewport != null ? createViewport : frustum.getClass().getMethod("sodium$createViewport");
            Object viewport = viewportOf.invoke(frustum);
            // after the view: the main view's next frame searches the graph again from its own camera (setupTerrain updates while the graph is
            // dirty), so none of this view's lists, collectors or visit stamps outlive it
            Runnable restore = () -> {
                try {
                    markGraphDirty.invoke(rsm);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    logOnce(e);
                }
            };
            try {
                markGraphDirty.invoke(rsm);
                update.invoke(rsm, camera, viewport, false);
                updateChunks.invoke(rsm, false);
                finalizeLists.invoke(rsm, viewport);
            } catch (ReflectiveOperationException | RuntimeException e) {
                restore.run();
                throw e;
            }
            return restore;
        } catch (ReflectiveOperationException | RuntimeException e) {
            logOnce(e);
            return null;
        }
    }

    /**
     * The shadow pass of a shader pack inside a second view: Iris sets the level renderer up again with the shadow map's own frustum, and keeps a
     * second set of Sodium's lists for it that only that setup fills. The view skips the setup, so its shadow map would be drawn from the sections
     * the main view's shadow pass had chosen. Builds the lists for this pass; nothing outside a shadow pass.
     */
    public static void shadowPass(Camera camera, Frustum frustum) {
        if (instanceNullable == null || camera == null || frustum == null || needsUpdate == null || !IrisState.shadowPass()) return;
        try {
            Object renderer = instanceNullable.invoke(null);
            Object rsm = renderer == null ? null : manager.get(renderer);
            if (rsm == null) return;
            Method viewportOf = createViewport != null ? createViewport : frustum.getClass().getMethod("sodium$createViewport");
            Object viewport = viewportOf.invoke(frustum);
            markGraphDirty.invoke(rsm);
            needsUpdate.invoke(rsm); // Iris hears here that its shadow lists are out of date
            update.invoke(rsm, camera, viewport, false);
            finalizeLists.invoke(rsm, viewport);
        } catch (ReflectiveOperationException | RuntimeException e) {
            logOnce(e);
        }
    }

    /**
     * Sodium has the section with the block origin {@code (x, y, z)}, so it draws it in a second view too. The game's own section grid does not
     * answer that under Sodium: Sodium replaces the setup that moves the grid along with the player.
     */
    public static boolean holds(int x, int y, int z) {
        if (!renders() || sectionAt == null) return false;
        try {
            Object renderer = instanceNullable.invoke(null);
            Object rsm = renderer == null ? null : manager.get(renderer);
            return rsm != null && sectionAt.invoke(rsm, x >> 4, y >> 4, z >> 4) != null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            logOnce(e);
            return false;
        }
    }

    /** Sodium draws the terrain, from section lists of its own. */
    public static boolean renders() {
        if (!resolved) resolve();
        return instanceNullable != null;
    }

    private static synchronized void resolve() {
        if (resolved) return;
        try {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("sodium")) return;
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            Class<?> renderer = Class.forName(RENDERER, false, loader);
            Class<?> rsm = Class.forName(MANAGER, false, loader);
            Class<?> viewport = Class.forName(VIEWPORT, false, loader);
            Method inst = renderer.getMethod("instanceNullable");
            Field mgr = renderer.getDeclaredField("renderSectionManager");
            mgr.setAccessible(true);
            Method upd = rsm.getMethod("update", Camera.class, viewport, boolean.class);
            Method fin = rsm.getMethod("finalizeRenderLists", viewport);
            Method chunks = rsm.getMethod("updateChunks", boolean.class);
            Method dirty = rsm.getMethod("markGraphDirty");
            try {
                createViewport = Frustum.class.getMethod("sodium$createViewport");
            } catch (NoSuchMethodException e) {
                createViewport = null; // looked up on the frustum's class at the call
            }
            manager = mgr;
            update = upd;
            finalizeLists = fin;
            updateChunks = chunks;
            markGraphDirty = dirty;
            needsUpdate = optional(rsm, "needsUpdate");
            sectionAt = optional(rsm, "getRenderSection", int.class, int.class, int.class);
            instanceNullable = inst;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            instanceNullable = null;
            logOnce(e);
        } finally {
            resolved = true;
        }
    }

    /**
     * A chunk the client took in outside its own range: Sodium hears of a chunk inside the game's packet method, which does not run for it, and
     * builds sections only for chunks it heard of. It learns of the chunk's light and its unload where it always does.
     */
    public static void chunkTaken(net.minecraft.client.multiplayer.ClientLevel level, int x, int z) {
        if (!trackerResolved) {
            trackerResolved = true;
            try {
                Class<?> holder = Class.forName("net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTrackerHolder");
                Method get = holder.getMethod("get", net.minecraft.client.multiplayer.ClientLevel.class);
                chunkAdded = get.getReturnType().getMethod("onChunkStatusAdded", int.class, int.class, int.class);
                trackerOf = get;
            } catch (ReflectiveOperationException | LinkageError e) {
                trackerOf = null; // no Sodium, or one that keeps its chunks another way: the far view draws them itself
            }
        }
        if (trackerOf == null) return;
        try {
            chunkAdded.invoke(trackerOf.invoke(null, level), x, z, HAS_BLOCK_DATA);
        } catch (ReflectiveOperationException | RuntimeException e) {
            logOnce(e);
        }
    }

    /** A method only one part of this class needs: without it that part does nothing ({@link #shadowPass}, {@link #holds}), the rest works on. */
    private static Method optional(Class<?> owner, String name, Class<?>... args) {
        try {
            Method m = owner.getDeclaredMethod(name, args);
            m.setAccessible(true);
            return m;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/SecondView").info("Sodium has no {}.{}: a legacy second world view goes without it", owner.getSimpleName(), name);
            return null;
        }
    }

    private static void logOnce(Throwable e) {
        if (failureLogged) return;
        failureLogged = true;
        org.slf4j.LoggerFactory.getLogger("LegacyConnector/SecondView").warn(
                "Sodium's render lists could not be built for a legacy second world view; it draws the main view's sections", e);
    }
}
