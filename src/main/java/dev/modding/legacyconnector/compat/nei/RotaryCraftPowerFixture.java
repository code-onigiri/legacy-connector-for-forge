package dev.modding.legacyconnector.compat.nei;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Dev machine audit fixture, RotaryCraft only (labelled, used by {@link MachineAudit} alone, easy to remove): RotaryCraft's own
 * machines take shaft power only from the block on their input side, which they read again every tick, so power cannot be set on
 * them. This places the mod's own infinite source there, as a player would build it: an industrial coil (advanced gear, coil type)
 * in creative mode, releasing at the given speed and torque while a redstone block on top powers it. The coil's facing is tried
 * one way per call until the machine reports speed.
 */
final class RotaryCraftPowerFixture {
    private static final String IO_MACHINE = "Reika.RotaryCraft.Base.TileEntity.TileEntityIOMachine";
    private static final String MACHINES = "Reika.RotaryCraft.Registry.MachineRegistry";
    private static final int COIL = 2; // TileEntityAdvancedGear.GearType.COIL; metadata = type * 4 + facing

    private RotaryCraftPowerFixture() {}

    /** Whether {@code te} is a RotaryCraft machine that reads its power from a neighbour. */
    static boolean applies(Object te) {
        for (Class<?> c = te.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals(IO_MACHINE)) return field(te, "read") != null;
        }
        return false;
    }

    /** Whether the machine reads its power from below or above (its input side is vertical). */
    static boolean readsVertically(Object te) {
        if (!applies(te)) return false;
        try {
            Object read = fieldValue(te, "read");
            return read != null && (Integer) read.getClass().getField("offsetY").get(read) != 0;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** The machine's current speed (its {@code omega}). */
    static int speed(Object te) {
        Object v = fieldValue(te, "omega");
        return v instanceof Number n ? n.intValue() : 0;
    }

    /**
     * One supply step: when the machine has no speed yet, (re)builds the coil on its input side facing the next way
     * ({@code attempt} 0-3). Returns true when the coil is in place.
     */
    static boolean supply(ServerLevel level, BlockPos at, Object te, int attempt, int omega, int torque) {
        try {
            Object read = fieldValue(te, "read");
            if (read == null) {
                why(te, "no input side yet");
                return false;
            }
            int dx = (Integer) read.getClass().getField("offsetX").get(read);
            int dy = (Integer) read.getClass().getField("offsetY").get(read);
            int dz = (Integer) read.getClass().getField("offsetZ").get(read);
            BlockPos src = at.offset(dx, dy, dz);
            Object world = te.getClass().getMethod("getWorldObj").invoke(te);
            Class<?> registry = Class.forName(MACHINES, true, te.getClass().getClassLoader());
            Object gears = registry.getMethod("valueOf", String.class).invoke(null, "ADVANCEDGEARS");
            Object block = registry.getMethod("getBlock").invoke(gears);
            Method setBlock = null;
            for (Method mm : world.getClass().getMethods()) {
                if (mm.getName().equals("setBlock") && mm.getParameterCount() == 6 && mm.getParameterTypes()[3].isInstance(block)) {
                    setBlock = mm;
                    break;
                }
            }
            if (setBlock == null) {
                why(te, "no setBlock on " + world.getClass().getName());
                return false;
            }
            BlockPos coilPos = src;
            if (dy != 0) {
                // a machine that reads from below or above (Extractor, Pulse Jet Furnace, Centrifuge): coils only face sideways, so a bevel
                // gear on the input side turns the coil's horizontal shaft vertical, as a player builds it
                Object bevels = registry.getMethod("valueOf", String.class).invoke(null, "BEVELGEARS");
                Object bevelBlock = registry.getMethod("getBlock").invoke(bevels);
                coilPos = src.east();
                for (BlockPos side : new BlockPos[] {src.east(), src.west(), src.north(), src.south()}) {
                    if (level.getBlockState(side).isAir()) {
                        coilPos = side;
                        break;
                    }
                }
                setBlock.invoke(world, src.getX(), src.getY(), src.getZ(), bevelBlock, registry.getMethod("getBlockMetadata").invoke(bevels), 3);
                Object bevel = tileAt(world, src);
                if (bevel == null || !orientBevel(bevel, world, src, coilPos.subtract(src), at.subtract(src))) {
                    why(te, "no bevel gear route at " + src);
                    return false;
                }
            }
            BlockPos away = coilPos.offset(coilPos.subtract(src.equals(coilPos) ? at : src)); // the coil's far side, clear of the machine
            level.setBlock(away, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            setBlock.invoke(world, coilPos.getX(), coilPos.getY(), coilPos.getZ(), block, COIL * 4 + (attempt & 3), 3);
            Object coil = tileAt(world, coilPos);
            if (coil == null) {
                why(te, "no coil tile after placing it at " + coilPos);
                return false;
            }
            BlockPos target = (dy != 0 ? src : at).subtract(coilPos);
            // DragonAPI tiles answer getBlockMetadata() from their own pseudo metadata, which the mod's placement code sets: without it the
            // coil reads as gear type 0 (a worm gear) facing 0, and never stores or releases
            int facing = facingToward(coil, world, coilPos, target.getX(), target.getY(), target.getZ(), attempt & 3);
            try {
                coil.getClass().getMethod("setBlockMetadata", int.class).invoke(coil, COIL * 4 + facing);
            } catch (NoSuchMethodException ignored) {
                // a tile that reads the block's metadata
            }
            coil.getClass().getMethod("setCreative", boolean.class).invoke(coil, true);
            Field energy = field(coil, "energy");
            if (energy != null) energy.setLong(coil, Long.MAX_VALUE / 4);
            coil.getClass().getMethod("setReleaseOmega", int.class).invoke(coil, omega);
            coil.getClass().getMethod("setReleaseTorque", int.class).invoke(coil, torque);
            level.setBlock(away, net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            why(te, e.toString());
            return false;
        }
    }

    /**
     * The coil facing (0-3) whose output side points at the machine (offset {@code tx, ty, tz} from the coil): the coil works out its own sides
     * ({@code getIOSides}) for each facing in turn. {@code fallback} when it cannot be asked.
     */
    private static int facingToward(Object coil, Object world, BlockPos src, int tx, int ty, int tz, int fallback) {
        try {
            Method sides = null;
            for (Class<?> c = coil.getClass(); c != null && sides == null; c = c.getSuperclass()) {
                for (Method mm : c.getDeclaredMethods()) {
                    if (mm.getName().equals("getIOSides") && mm.getParameterCount() == 5) {
                        sides = mm;
                        break;
                    }
                }
            }
            if (sides == null) return fallback;
            sides.setAccessible(true);
            Method setMeta = coil.getClass().getMethod("setBlockMetadata", int.class);
            for (int f = 0; f < 4; f++) {
                setMeta.invoke(coil, COIL * 4 + f);
                sides.invoke(coil, world, src.getX(), src.getY(), src.getZ(), COIL * 4 + f);
                Object write = fieldValue(coil, "write");
                if (write == null) continue;
                int wx = (Integer) write.getClass().getField("offsetX").get(write);
                int wy = (Integer) write.getClass().getField("offsetY").get(write);
                int wz = (Integer) write.getClass().getField("offsetZ").get(write);
                if (wx == tx && wy == ty && wz == tz) return f;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // fall back to trying facings one per call
        }
        return fallback;
    }

    private static Object tileAt(Object world, BlockPos p) throws ReflectiveOperationException {
        return world.getClass().getMethod("getTileEntity", int.class, int.class, int.class).invoke(world, p.getX(), p.getY(), p.getZ());
    }

    /** Sets the bevel gear's {@code direction} to the one whose read side is offset {@code from} and write side offset {@code to}. */
    private static boolean orientBevel(Object bevel, Object world, BlockPos at, BlockPos from, BlockPos to) throws ReflectiveOperationException {
        Field direction = field(bevel, "direction");
        Method sides = null;
        for (Class<?> c = bevel.getClass(); c != null && sides == null; c = c.getSuperclass()) {
            for (Method mm : c.getDeclaredMethods()) {
                if (mm.getName().equals("getIOSides") && mm.getParameterCount() == 4) {
                    sides = mm;
                    break;
                }
            }
        }
        if (direction == null || sides == null) return false;
        sides.setAccessible(true);
        for (int d = 0; d < 64; d++) {
            direction.setInt(bevel, d);
            try {
                sides.invoke(bevel, world, at.getX(), at.getY(), at.getZ());
            } catch (java.lang.reflect.InvocationTargetException e) {
                break; // past the last direction
            }
            if (offsetIs(fieldValue(bevel, "read"), from) && offsetIs(fieldValue(bevel, "write"), to)) return true;
        }
        return false;
    }

    private static boolean offsetIs(Object dir, BlockPos o) throws ReflectiveOperationException {
        return dir != null && (Integer) dir.getClass().getField("offsetX").get(dir) == o.getX()
                && (Integer) dir.getClass().getField("offsetY").get(dir) == o.getY() && (Integer) dir.getClass().getField("offsetZ").get(dir) == o.getZ();
    }

    /** The machine's and its input neighbour's power fields, for a machine that never got speed. */
    static String describe(Object te) {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append("machine read=").append(fieldValue(te, "read")).append(" omega=").append(fieldValue(te, "omega"))
                    .append(" torque=").append(fieldValue(te, "torque")).append(" ticks=").append(fieldValue(te, "ticksExisted"))
                    .append(" lastTick=").append(fieldValue(te, "lastTickCall"));
            Object read = fieldValue(te, "read");
            if (read == null) return sb.toString();
            int dx = (Integer) read.getClass().getField("offsetX").get(read);
            int dy = (Integer) read.getClass().getField("offsetY").get(read);
            int dz = (Integer) read.getClass().getField("offsetZ").get(read);
            Object world = te.getClass().getMethod("getWorldObj").invoke(te);
            int x = (Integer) fieldValue(te, "xCoord") + dx, y = (Integer) fieldValue(te, "yCoord") + dy, z = (Integer) fieldValue(te, "zCoord") + dz;
            Object coil = world.getClass().getMethod("getTileEntity", int.class, int.class, int.class).invoke(world, x, y, z);
            sb.append(" | neighbour ").append(coil == null ? "none" : coil.getClass().getSimpleName());
            Object meta = world.getClass().getMethod("getBlockMetadata", int.class, int.class, int.class).invoke(world, x, y, z);
            sb.append(" meta=").append(meta);
            if (coil != null) {
                for (String f : new String[] {"write", "omega", "torque", "power", "isReleasing", "releaseOmega", "releaseTorque", "energy", "enabled", "isCreative", "ticksExisted", "lastTickCall", "redstoneInput", "pseudometa"}) {
                    sb.append(' ').append(f).append('=').append(fieldValue(coil, f));
                }
                try {
                    sb.append(" redstone=").append(coil.getClass().getMethod("hasRedstoneSignal").invoke(coil));
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    sb.append(" redstone=?");
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            sb.append(" (").append(e).append(')');
        }
        return sb.toString();
    }

    private static final java.util.Set<String> TOLD = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Why the fixture could not be built, once per machine class. */
    private static void why(Object te, String reason) {
        if (TOLD.add(te.getClass().getName())) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/MachineAudit").info("MACHINE TEST: no coil for {}: {}", te.getClass().getName(), reason);
        }
    }

    private static Field field(Object o, String name) {
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException | RuntimeException | LinkageError ignored) {
                // look further up
            }
        }
        return null;
    }

    private static Object fieldValue(Object o, String name) {
        try {
            Field f = field(o, name);
            return f == null ? null : f.get(o);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
