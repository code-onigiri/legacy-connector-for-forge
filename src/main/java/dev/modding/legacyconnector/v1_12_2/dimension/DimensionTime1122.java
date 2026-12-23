package dev.modding.legacyconnector.v1_12_2.dimension;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.WorldProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelTimeAccess;
import dev.modding.legacyconnector.v1_12_2.bridge.WorldBridge1122;
import org.slf4j.LoggerFactory;

/**
 * A 1.12.2 dimension's sun, moon and weather come from its provider, as 1.12.2's did: {@code calculateCelestialAngle} and
 * {@code getMoonPhase} for the modern level's {@code getTimeOfDay} / {@code getMoonPhase} (the sky, sky light, night mobs and beds then
 * agree with the mod, for example a dimension kept at dusk), and {@code updateWeather} each tick for a provider that runs weather of its own.
 * The provider also decides which mobs may spawn ({@code setAllowedSpawnTypes}) and in which chunks lightning strikes and snow and ice form.
 * Only providers that declare the method are asked; others keep the modern answer.
 */
public final class DimensionTime1122 {
    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final Map<ResourceKey<Level>, Boolean> LEGACY = new ConcurrentHashMap<>();
    private static final java.util.Set<Class<?>> WEATHER_FAILURES = ConcurrentHashMap.newKeySet();
    private static final java.util.Set<String> HOOK_FAILURES = ConcurrentHashMap.newKeySet();

    /** Per provider class: declares calculateCelestialAngle, getMoonPhase, updateWeather, setAllowedSpawnTypes, canDoLightning, canDoRainSnowIce. */
    private static final ClassValue<boolean[]> OVERRIDES = new ClassValue<>() {
        @Override
        protected boolean[] computeValue(Class<?> type) {
            return new boolean[] {declares(type, "calculateCelestialAngle", long.class, float.class), declares(type, "getMoonPhase", long.class),
                    declares(type, "updateWeather"), declares(type, "setAllowedSpawnTypes", boolean.class, boolean.class),
                    declares(type, "canDoLightning", legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk.class),
                    declares(type, "canDoRainSnowIce", legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk.class)};
        }
    };

    private DimensionTime1122() {}

    static boolean declares(Class<?> type, String name, Class<?>... params) {
        for (Class<?> k = type; k != null && k != WorldProvider.class && k != Object.class; k = k.getSuperclass()) {
            if (k.getName().startsWith("legacyconnector.")) return false; // the shim's own providers keep the modern answer
            try {
                k.getDeclaredMethod(name, params);
                return true;
            } catch (NoSuchMethodException ignored) {
                // keep looking up
            } catch (LinkageError e) {
                return false;
            }
        }
        return false;
    }

    private static boolean legacyDimension(Level level) {
        return LEGACY.computeIfAbsent(level.dimension(), key -> Dimensions1122.idOf(key.location()) != null);
    }

    private static WorldProvider provider(World view) {
        return view == null ? null : World.mcc$get$provider(view);
    }

    /** {@code getTimeOfDay}: the provider's celestial angle for the world's time. */
    public static float timeOfDay(LevelTimeAccess access, float partialTick, float nativeAngle) {
        if (ACTIVE.get() || !(access instanceof Level level) || !legacyDimension(level)) return nativeAngle;
        ACTIVE.set(Boolean.TRUE);
        try {
            World view = WorldBridge1122.wrap(level);
            WorldProvider provider = provider(view);
            if (provider == null || !OVERRIDES.get(provider.getClass())[0]) return nativeAngle;
            float angle = provider.calculateCelestialAngle(view.getWorldTime(), partialTick);
            return Float.isFinite(angle) ? angle : nativeAngle;
        } catch (RuntimeException | LinkageError e) {
            return nativeAngle;
        } finally {
            ACTIVE.set(Boolean.FALSE);
        }
    }

    /** {@code getMoonPhase}: the provider's moon phase for the world's time. */
    public static int moonPhase(LevelTimeAccess access, int nativePhase) {
        if (ACTIVE.get() || !(access instanceof Level level) || !legacyDimension(level)) return nativePhase;
        ACTIVE.set(Boolean.TRUE);
        try {
            World view = WorldBridge1122.wrap(level);
            WorldProvider provider = provider(view);
            if (provider == null || !OVERRIDES.get(provider.getClass())[1]) return nativePhase;
            return Math.floorMod(provider.getMoonPhase(view.getWorldTime()), 8);
        } catch (RuntimeException | LinkageError e) {
            return nativePhase;
        } finally {
            ACTIVE.set(Boolean.FALSE);
        }
    }

    /** The server set which mobs may spawn (start, change of difficulty): 1.12.2 asked each dimension's provider, which may decide otherwise. */
    public static void spawnTypes(net.minecraft.server.level.ServerLevel level, boolean hostile, boolean peaceful) {
        if (!legacyDimension(level) && !(level.dimension() == Level.OVERWORLD && SwitchGenerator1122.replaced())) return;
        WorldProvider provider = null;
        try {
            provider = provider(WorldBridge1122.wrap(level));
            if (provider != null && OVERRIDES.get(provider.getClass())[3]) provider.setAllowedSpawnTypes(hostile, peaceful);
        } catch (RuntimeException | LinkageError e) {
            failed(provider, "setAllowedSpawnTypes", e);
        }
    }

    /** Whether lightning may strike in a chunk ({@code canDoLightning}). */
    public static boolean lightning(Level level, int chunkX, int chunkZ) {
        return weatherIn(level, chunkX, chunkZ, 4);
    }

    /** Whether water freezes and snow falls in a chunk ({@code canDoRainSnowIce}). */
    public static boolean snowAndIce(Level level, int chunkX, int chunkZ) {
        return weatherIn(level, chunkX, chunkZ, 5);
    }

    private static boolean weatherIn(Level level, int chunkX, int chunkZ, int hook) {
        if (!legacyDimension(level)) return true;
        WorldProvider provider = null;
        try {
            World view = WorldBridge1122.wrap(level);
            provider = provider(view);
            if (provider == null || !OVERRIDES.get(provider.getClass())[hook]) return true;
            var chunk = view.getChunk(chunkX, chunkZ);
            return hook == 4 ? provider.canDoLightning(chunk) : provider.canDoRainSnowIce(chunk);
        } catch (RuntimeException | LinkageError e) {
            failed(provider, hook == 4 ? "canDoLightning" : "canDoRainSnowIce", e);
            return true;
        }
    }

    private static void failed(WorldProvider provider, String hook, Throwable e) {
        if (provider != null && HOOK_FAILURES.add(provider.getClass().getName() + "#" + hook)) {
            LoggerFactory.getLogger("LegacyConnector/Dimensions").warn("{} of {} failed (logged once)", hook, provider.getClass().getName(), e);
        }
    }

    /** Start of a level's tick: 1.12.2's {@code World.updateWeather} asked the provider first. */
    public static void weather(Level level) {
        if (!legacyDimension(level)) return;
        WorldProvider provider;
        try {
            provider = provider(WorldBridge1122.wrap(level));
        } catch (RuntimeException | LinkageError e) {
            return;
        }
        if (provider == null || !OVERRIDES.get(provider.getClass())[2]) return;
        try {
            provider.updateWeather();
        } catch (RuntimeException | LinkageError e) {
            if (WEATHER_FAILURES.add(provider.getClass())) {
                LoggerFactory.getLogger("LegacyConnector/Dimensions").warn("updateWeather of {} failed (logged once)", provider.getClass().getName(), e);
            }
        }
    }
}
