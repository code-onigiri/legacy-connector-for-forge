package dev.modding.legacyconnector.v1_7_10.bridge;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityList;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyItemHolder;

/**
 * Forge 1.7.10's custom item entities: when a dropped stack's entity joined the world and the item's {@code hasCustomEntity} said yes, the
 * entity {@code createEntity} returned took its place (items that float, burn or never despawn). The mod's entity is spawned the way legacy
 * code spawns one, on the next server tick, so it is hosted and synced like any other.
 */
public final class CustomItemEntities1710 {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Items");
    /** Set while a replacement is spawned: a mod that returns a plain item entity must not be asked again for it. */
    private static final ThreadLocal<Boolean> SPAWNING = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final java.util.Set<Class<?>> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Whether the item's class answers {@code hasCustomEntity} itself (the shim's answer is no). */
    private static final ClassValue<Boolean> CUSTOM = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> k = type; k != null && !k.getName().startsWith("legacyconnector."); k = k.getSuperclass()) {
                try {
                    k.getDeclaredMethod("hasCustomEntity", ItemStack.class);
                    return true;
                } catch (NoSuchMethodException ignored) {
                    // keep looking up
                } catch (LinkageError e) {
                    return false;
                }
            }
            return false;
        }
    };

    private CustomItemEntities1710() {}

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, CustomItemEntities1710::onJoin);
    }

    /** Explicitly spawned EntityItem subclasses already have a vanilla item entity as their backing object. */
    public static EntityItem customDrop(ItemEntity item) {
        return EntityBridge.knownView(item) instanceof EntityItem drop && drop.getClass() != EntityItem.class ? drop : null;
    }

    public static void save(ItemEntity item, net.minecraft.nbt.CompoundTag tag) {
        EntityItem drop = customDrop(item);
        if (drop == null) return;
        String id = EntityList.classToStringMapping.get(drop.getClass());
        if (id == null) return;
        NBTTagCompound data = new NBTTagCompound();
        drop.mcc$writeEntityToNBT(data);
        tag.putString("legacyconnector:drop1710", id);
        if (!data.mcc$modern().isEmpty()) tag.put("legacyconnector:dropData1710", data.mcc$modern());
    }

    public static void load(ItemEntity item, net.minecraft.nbt.CompoundTag tag) {
        if (!tag.contains("legacyconnector:drop1710", 8)) return;
        String id = tag.getString("legacyconnector:drop1710");
        Class<?> type = EntityList.stringToClassMapping.get(id);
        if (type == null || !EntityItem.class.isAssignableFrom(type) || type == EntityItem.class) return;
        if (EntityList.createEntityByName(id, World.mcc$wrap(item.level())) instanceof EntityItem drop) {
            EntityBridge.bind(drop, item);
            drop.mcc$readEntityFromNBT(new NBTTagCompound(tag.getCompound("legacyconnector:dropData1710")));
        }
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.isCanceled() || SPAWNING.get() || !(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ItemEntity item)
                || item.getClass() != ItemEntity.class || customDrop(item) != null) return;
        var stack = item.getItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof LegacyItemHolder holder) || !(holder.legacyItem() instanceof Item legacy)
                || !CUSTOM.get(legacy.getClass())) return;
        World world = World.mcc$wrap(level);
        Entity made;
        try {
            ItemStack legacyStack = ItemStack.mcc$wrap(stack);
            if (!legacy.hasCustomEntity(legacyStack)) return;
            made = legacy.createEntity(world, EntityBridge.wrap(item), legacyStack);
        } catch (RuntimeException | LinkageError ex) {
            if (WARNED.add(legacy.getClass())) LOG.warn("The custom item entity of {} failed; the plain item entity stays", legacy.getClass().getName(), ex);
            return;
        }
        if (made == null) return;
        e.setCanceled(true);
        item.discard();
        var server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            SPAWNING.set(Boolean.TRUE);
            try {
                world.spawnEntityInWorld(made);
            } catch (RuntimeException | LinkageError ex) {
                if (WARNED.add(made.getClass())) LOG.warn("The custom item entity {} could not be spawned", made.getClass().getName(), ex);
            } finally {
                SPAWNING.set(Boolean.FALSE);
            }
        }));
    }
}
