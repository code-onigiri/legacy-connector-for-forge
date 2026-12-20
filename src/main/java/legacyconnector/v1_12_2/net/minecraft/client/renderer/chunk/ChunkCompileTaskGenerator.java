package legacyconnector.v1_12_2.net.minecraft.client.renderer.chunk;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.RegionRenderCacheBuilder;

/**
 * 1.12.2 ChunkCompileTaskGenerator: one compile or translucency resort of a {@link RenderChunk}, with the buffers it draws into and the
 * {@link CompiledChunk} it fills. 1.21 runs its own section tasks; the coremod hook places of those tasks hand legacy code one of these for the task.
 */
public class ChunkCompileTaskGenerator implements Comparable<ChunkCompileTaskGenerator> {
    private final RenderChunk mcc$renderChunk;
    private final ReentrantLock mcc$lock = new ReentrantLock();
    private final List<Runnable> mcc$finishRunnables = new ArrayList<>();
    private final Type mcc$type;
    private final double mcc$distanceSq;
    private RegionRenderCacheBuilder mcc$regionRenderCacheBuilder;
    private CompiledChunk mcc$compiledChunk;
    private Status mcc$status = Status.PENDING;
    private boolean mcc$finished;

    public ChunkCompileTaskGenerator(RenderChunk renderChunkIn, Type typeIn, double distanceSqIn) {
        mcc$renderChunk = renderChunkIn;
        mcc$type = typeIn;
        mcc$distanceSq = distanceSqIn;
    }

    public Status getStatus() {
        return mcc$status;
    }

    public RenderChunk getRenderChunk() {
        return mcc$renderChunk;
    }

    public CompiledChunk getCompiledChunk() {
        return mcc$compiledChunk;
    }

    public void setCompiledChunk(CompiledChunk compiledChunkIn) {
        mcc$compiledChunk = compiledChunkIn;
    }

    public RegionRenderCacheBuilder getRegionRenderCacheBuilder() {
        return mcc$regionRenderCacheBuilder;
    }

    public void setRegionRenderCacheBuilder(RegionRenderCacheBuilder regionRenderCacheBuilderIn) {
        mcc$regionRenderCacheBuilder = regionRenderCacheBuilderIn;
    }

    public void setStatus(Status statusIn) {
        mcc$lock.lock();
        try {
            mcc$status = statusIn;
        } finally {
            mcc$lock.unlock();
        }
    }

    public void finish() {
        mcc$lock.lock();
        try {
            if (mcc$type == Type.REBUILD_CHUNK && mcc$status != Status.DONE) mcc$renderChunk.setNeedsUpdate(false);
            mcc$finished = true;
            mcc$status = Status.DONE;
            for (Runnable runnable : mcc$finishRunnables) runnable.run();
        } finally {
            mcc$lock.unlock();
        }
    }

    public void addFinishRunnable(Runnable runnable) {
        mcc$lock.lock();
        try {
            mcc$finishRunnables.add(runnable);
            if (mcc$finished) runnable.run();
        } finally {
            mcc$lock.unlock();
        }
    }

    public ReentrantLock getLock() {
        return mcc$lock;
    }

    public Type getType() {
        return mcc$type;
    }

    public boolean isFinished() {
        return mcc$finished;
    }

    @Override
    public int compareTo(ChunkCompileTaskGenerator other) {
        return Double.compare(mcc$distanceSq, other.mcc$distanceSq);
    }

    public double getDistanceSq() {
        return mcc$distanceSq;
    }

    public static enum Status {
        PENDING,
        COMPILING,
        UPLOADING,
        DONE;
    }

    public static enum Type {
        REBUILD_CHUNK,
        RESORT_TRANSPARENCY;
    }
}
