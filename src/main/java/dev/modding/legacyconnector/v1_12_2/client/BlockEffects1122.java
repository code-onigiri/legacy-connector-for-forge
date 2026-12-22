package dev.modding.legacyconnector.v1_12_2.client;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Block;
import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.client.extensions.common.IClientBlockExtensions;
import dev.modding.legacyconnector.v1_12_2.bridge.StatesBridge1122;
import dev.modding.legacyconnector.v1_12_2.bridge.WorldBridge1122;
import org.slf4j.LoggerFactory;

/**
 * Forge's {@code Block.addDestroyEffects} and {@code addHitEffects}: a block whose look comes from its tile entity (cables, facades)
 * spawns its own breaking and digging particles there and returns true; otherwise the game spawns the usual ones.
 */
public final class BlockEffects1122 implements IClientBlockExtensions {
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    /** The block asks for this in its constructor, before it knows its legacy block. */
    private final Legacy1122Block host;

    private BlockEffects1122(Legacy1122Block host) {
        this.host = host;
    }

    public static IClientBlockExtensions of(Legacy1122Block host) {
        return new BlockEffects1122(host);
    }

    private legacyconnector.v1_12_2.net.minecraft.block.Block block() {
        return host.mcc$core().legacy();
    }

    @Override
    public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine manager) {
        try {
            return block().addDestroyEffects(WorldBridge1122.wrap(level), new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos(pos.getX(), pos.getY(), pos.getZ()),
                    Minecraft.getMinecraft().effectRenderer);
        } catch (RuntimeException | LinkageError e) {
            failed(e);
            return false;
        }
    }

    @Override
    public boolean addHitEffects(BlockState state, Level level, HitResult target, ParticleEngine manager) {
        if (!(target instanceof BlockHitResult)) return false;
        try {
            var legacy = StatesBridge1122.toLegacy(state);
            return legacy != null && block().addHitEffects(legacy, WorldBridge1122.wrap(level), RayTraceResult.mcc$of(target), Minecraft.getMinecraft().effectRenderer);
        } catch (RuntimeException | LinkageError e) {
            failed(e);
            return false;
        }
    }

    private void failed(Throwable e) {
        if (FAILED.add(block().getClass().getName())) {
            LoggerFactory.getLogger("LegacyConnector/Client").warn("Block particles of {} failed, drawing the usual ones: {}", block().getClass().getName(), e.toString(), e);
        }
    }
}
