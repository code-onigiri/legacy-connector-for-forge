package dev.modding.legacyconnector.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import org.joml.Matrix4f;

/**
 * From 1.9 to 1.14 an entity renderer could ask for a second pass ({@code isMultipass}, {@code renderMultipass}; Mojang: {@code hasSecondPass},
 * {@code renderSecondPass}), which the game ran after every entity had been drawn: a boat keeps the water out of its hull there, other mods draw the see-through
 * parts of a vehicle. 1.15 dropped it. The passes asked for while the level's entities are drawn are kept and run after the block entities, before the water.
 * Render thread only.
 */
public final class SecondPasses {
    /** One entity's second pass, with the pose its first one had. */
    public interface Pass {
        void draw(PoseStack pose, MultiBufferSource buffers);
    }

    record Kept(PoseStack pose, Matrix4f view, Pass pass) {}

    /** The passes of one level's drawing. */
    static final class Collector {
        private final Map<Object, Kept> kept = new LinkedHashMap<>();
        private boolean collecting;

        void start() {
            kept.clear();
            collecting = true;
        }

        /** Keeps one pass per entity, the last one asked for; nothing outside a level's drawing. */
        void add(Object entity, PoseStack pose, Matrix4f view, Pass pass) {
            if (collecting) kept.put(entity, new Kept(copy(pose), new Matrix4f(view), pass));
        }

        /** Ends the collecting: the passes drawn in {@code view}. One drawn in another view (a second camera, a shadow map) is dropped. */
        List<Kept> finish(Matrix4f view) {
            collecting = false;
            List<Kept> out = new ArrayList<>();
            for (Kept k : kept.values()) if (k.view().equals(view, 1.0E-4F)) out.add(k);
            kept.clear();
            return out;
        }
    }

    private static final Collector COLLECTOR = new Collector();
    private static boolean installed;

    private SecondPasses() {}

    /** Keeps the pass for the end of the entities; nothing outside the drawing of a level (a GUI had no second pass). */
    public static void add(Entity entity, PoseStack pose, Pass pass) {
        if (!installed) {
            installed = true; // the first frame goes without
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, SecondPasses::onStage);
        }
        COLLECTOR.add(entity, pose, RenderSystem.getModelViewMatrix(), pass);
    }

    private static PoseStack copy(PoseStack pose) {
        PoseStack copy = new PoseStack();
        copy.last().pose().set(pose.last().pose());
        copy.last().normal().set(pose.last().normal());
        return copy;
    }

    /** Iris draws its shadow map before the sky, so nothing of it is collected. */
    private static void onStage(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            COLLECTOR.start();
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            List<Kept> passes = COLLECTOR.finish(RenderSystem.getModelViewMatrix());
            if (!passes.isEmpty()) run(passes);
        }
    }

    private static void run(List<Kept> passes) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        // the entities must be on screen before a pass that writes depth alone. Iris keeps all of them until just before the water, with or without a
        // shader pack, and draws them early for endBatch() only (its endLastBatch() has nothing to end)
        buffers.endBatch();
        for (Kept k : passes) k.pass().draw(k.pose(), buffers);
        buffers.endBatch();
    }
}
