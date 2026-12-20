package legacyconnector.v1_12_2.net.minecraft.client.renderer.chunk;

import com.google.common.collect.MapMaker;
import java.lang.ref.WeakReference;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.BufferBuilder;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderGlobal;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.vertex.VertexBuffer;
import legacyconnector.v1_12_2.net.minecraft.util.BlockRenderLayer;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesR8B1122;

/**
 * 1.12.2 RenderChunk: one 16x16x16 section of the chunk renderer. In the 1.21 game each section is a {@code ChunkRenderDispatcher.RenderChunk}; a
 * RenderChunk here is a view of one ({@link #mcc$view}, one view per section for its whole life, so legacy code that keys maps by the RenderChunk sees
 * the same object every frame), reading its position, compiled state and dirty flags from it. A RenderChunk that legacy code creates itself is detached
 * (its own position, nothing compiled). The section is held weakly: views live in a weak map keyed by the section, which must not keep it alive.
 *
 * <p>The chunk renderer's coremod hook places of 1.12.2 ({@code CoremodSitesR8B1122}) hand these views to legacy hooks at 1.21's places: drawing a section
 * layer, moving a section, compiling, uploading and resorting it.
 */
public class RenderChunk {
    public static int renderChunksUpdated;

    private static final ConcurrentMap<ChunkRenderDispatcher.RenderChunk, RenderChunk> MCC_VIEWS = new MapMaker().weakKeys().makeMap();

    private final WeakReference<ChunkRenderDispatcher.RenderChunk> mcc$section;
    private final int mcc$index;
    private final ReentrantLock mcc$lockCompileTask = new ReentrantLock();
    private final BlockPos.MutableBlockPos mcc$detachedPosition = new BlockPos.MutableBlockPos(-1, -1, -1);
    private volatile Position mcc$position;
    private int mcc$frameIndex = -1;
    /** Detached: the compiled chunk legacy code set. */
    private CompiledChunk mcc$detachedCompiled = CompiledChunk.DUMMY;
    /** A view: the last compiled section seen and its view; a compile's fresh compiled chunk waiting for the section it produced. */
    private ChunkRenderDispatcher.CompiledChunk mcc$seen;
    private CompiledChunk mcc$seenView;
    private CompiledChunk mcc$pending;

    private static final class Position {
        final long key;
        final BlockPos pos;

        Position(long key, BlockPos pos) {
            this.key = key;
            this.pos = pos;
        }
    }

    public RenderChunk(World worldIn, RenderGlobal renderGlobalIn, int indexIn) {
        mcc$section = null;
        mcc$index = indexIn;
    }

    private RenderChunk(ChunkRenderDispatcher.RenderChunk section) {
        mcc$section = new WeakReference<>(section);
        mcc$index = section.index;
    }

    /** The view of a 1.21 section (the same object for the section's whole life). */
    public static RenderChunk mcc$view(ChunkRenderDispatcher.RenderChunk section) {
        RenderChunk view = MCC_VIEWS.get(section);
        return view != null ? view : MCC_VIEWS.computeIfAbsent(section, RenderChunk::new);
    }

    /** The 1.21 section this is a view of, or null (detached, or the section is gone). */
    public ChunkRenderDispatcher.RenderChunk mcc$section() {
        return mcc$section == null ? null : mcc$section.get();
    }

    /** The index of the section in the renderer's grid. */
    public int mcc$index() {
        return mcc$index;
    }

    public BlockPos getPosition() {
        ChunkRenderDispatcher.RenderChunk section = mcc$section();
        if (section == null) return mcc$detachedPosition;
        net.minecraft.core.BlockPos origin = section.getOrigin();
        int x = origin.getX(), y = origin.getY(), z = origin.getZ();
        long key = net.minecraft.core.BlockPos.asLong(x, y, z);
        Position p = mcc$position;
        if (p == null || p.key != key) mcc$position = p = new Position(key, new BlockPos(x, y, z));
        return p.pos;
    }

    /** 1.12 repositioned its chunks through this; the sections of the 1.21 game are placed by the game, so a view ignores it. */
    public void setPosition(int x, int y, int z) {
        if (mcc$section != null) return;
        if (x != mcc$detachedPosition.getX() || y != mcc$detachedPosition.getY() || z != mcc$detachedPosition.getZ()) {
            // coremod hook site (no-op unless listed)
            if (CoremodSitesR8B1122.SECTION_MOVED.listed() && CoremodSitesR8B1122.SECTION_MOVED.active()) CoremodSitesR8B1122.SECTION_MOVED.fire(this, x, y, z);
            mcc$detachedPosition.setPos(x, y, z);
        }
    }

    public BlockPos getBlockPosOffset16(EnumFacing facing) {
        ChunkRenderDispatcher.RenderChunk section = mcc$section();
        if (section == null) {
            return new BlockPos(mcc$detachedPosition.getX() + facing.getXOffset() * 16, mcc$detachedPosition.getY() + facing.getYOffset() * 16,
                    mcc$detachedPosition.getZ() + facing.getZOffset() * 16);
        }
        net.minecraft.core.BlockPos p = section.getRelativeOrigin(net.minecraft.core.Direction.from3DDataValue(facing.getIndex()));
        return new BlockPos(p.getX(), p.getY(), p.getZ());
    }

    public boolean setFrameIndex(int frameIndexIn) {
        if (mcc$frameIndex == frameIndexIn) return false;
        mcc$frameIndex = frameIndexIn;
        return true;
    }

    /** 1.21 owns the section's vertex buffers (and their format): legacy code gets none. */
    public VertexBuffer getVertexBufferByLayer(int layer) {
        return null;
    }

    public ReentrantLock getLockCompileTask() {
        return mcc$lockCompileTask;
    }

    /** Squared distance of the section's centre to the camera. */
    public double getDistanceSq() {
        BlockPos pos = getPosition();
        net.minecraft.world.phys.Vec3 camera = CoremodSitesR8B1122.camera();
        if (camera == null) return 0.0D;
        double dx = pos.getX() + 8.0D - camera.x, dy = pos.getY() + 8.0D - camera.y, dz = pos.getZ() + 8.0D - camera.z;
        return dx * dx + dy * dy + dz * dz;
    }

    public synchronized CompiledChunk getCompiledChunk() {
        ChunkRenderDispatcher.RenderChunk section = mcc$section();
        if (section == null) return mcc$section == null ? mcc$detachedCompiled : CompiledChunk.DUMMY;
        ChunkRenderDispatcher.CompiledChunk compiled = section.getCompiledChunk();
        if (compiled == null || compiled == ChunkRenderDispatcher.CompiledChunk.UNCOMPILED) return CompiledChunk.DUMMY;
        if (compiled != mcc$seen) {
            CompiledChunk pending = mcc$pending;
            mcc$pending = null;
            mcc$seenView = pending != null ? pending.mcc$attach(compiled) : CompiledChunk.mcc$view(compiled);
            mcc$seen = compiled;
        }
        return mcc$seenView;
    }

    public synchronized void setCompiledChunk(CompiledChunk compiledChunkIn) {
        if (mcc$section == null) mcc$detachedCompiled = compiledChunkIn;
        else mcc$pending = compiledChunkIn; // becomes the view of the section the game compiles next
    }

    /** A compile of the section finished with this legacy compiled chunk: it becomes the view of the section's next compiled state. */
    public synchronized void mcc$compiled(CompiledChunk compiled) {
        mcc$pending = compiled;
    }

    public void setNeedsUpdate(boolean immediate) {
        ChunkRenderDispatcher.RenderChunk section = mcc$section();
        if (section != null) section.setDirty(immediate);
    }

    public void clearNeedsUpdate() {
        ChunkRenderDispatcher.RenderChunk section = mcc$section();
        if (section != null) section.setNotDirty();
    }

    public boolean needsUpdate() {
        ChunkRenderDispatcher.RenderChunk section = mcc$section();
        return section != null && section.isDirty();
    }

    public boolean needsImmediateUpdate() {
        ChunkRenderDispatcher.RenderChunk section = mcc$section();
        return section != null && section.isDirty() && section.isDirtyFromPlayer();
    }

    /** 1.12: starts a layer's buffer (quads in the block format) with its origin at the section's corner. */
    public void preRenderBlocks(BufferBuilder buffer, BlockPos pos) {
        buffer.begin(7, DefaultVertexFormats.BLOCK);
        buffer.setTranslation(-pos.getX(), -pos.getY(), -pos.getZ());
    }

    /** 1.12: ends a layer's buffer; the translucent layer is sorted for the camera and its vertex state kept. */
    public void postRenderBlocks(BlockRenderLayer layer, float x, float y, float z, BufferBuilder buffer, CompiledChunk compiled) {
        // coremod hook site (no-op unless listed)
        if (CoremodSitesR8B1122.POST_RENDER.listed() && CoremodSitesR8B1122.POST_RENDER.active()) CoremodSitesR8B1122.POST_RENDER.fire(this, layer, x, y, z, buffer, compiled);
        if (layer == BlockRenderLayer.TRANSLUCENT && !compiled.isLayerEmpty(layer) && buffer.getVertexFormat() != null) {
            buffer.sortVertexData(x, y, z);
            compiled.setState(buffer.getVertexState());
        }
        if (buffer.isDrawing) buffer.finishDrawing();
    }

    /** 1.12: sorts the translucent layer again for a new camera position. */
    public void resortTransparency(float x, float y, float z, ChunkCompileTaskGenerator generator) {
        // coremod hook site (no-op unless listed): such a hook does the whole resort itself
        if (CoremodSitesR8B1122.RESORT.listed() && CoremodSitesR8B1122.RESORT.active()) {
            CoremodSitesR8B1122.RESORT.fire(this, x, y, z, generator);
            return;
        }
        CompiledChunk compiled = generator.getCompiledChunk();
        if (compiled == null || compiled.getState() == null || compiled.isLayerEmpty(BlockRenderLayer.TRANSLUCENT) || generator.getRegionRenderCacheBuilder() == null) return;
        BufferBuilder buffer = generator.getRegionRenderCacheBuilder().getWorldRendererByLayer(BlockRenderLayer.TRANSLUCENT);
        preRenderBlocks(buffer, getPosition());
        buffer.setVertexState(compiled.getState());
        postRenderBlocks(BlockRenderLayer.TRANSLUCENT, x, y, z, buffer, compiled);
    }
}
