package legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler;

import dev.modding.legacyconnector.core.LegacyMods;
import dev.modding.legacyconnector.core.event.ReflectiveEventBus;
import legacyconnector.v1_7_10.cpw.mods.fml.common.Loader;
import legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer;

/** A {@code @SubscribeEvent} method as an entry of an event's listener list (Forge generated a class per handler). */
public class ASMEventHandler implements IEventListener {
    private final ReflectiveEventBus.ListenerView view;
    private final EventPriority priority;
    /** The mod that registered the handler, never null as in Forge (mods collect them through an access transformer or a mixin accessor: MobsInfo). */
    private final ModContainer owner;

    ASMEventHandler(ReflectiveEventBus.ListenerView view, EventPriority priority) {
        this.view = view;
        this.priority = priority;
        Object target = view.owner();
        this.owner = target == null ? Loader.instance().getMinecraftModContainer() : OWNERS.get(target instanceof Class<?> c ? c : target.getClass());
    }

    private static final ClassValue<ModContainer> OWNERS = new ClassValue<>() {
        @Override
        protected ModContainer computeValue(Class<?> handler) {
            for (var record : LegacyMods.all()) {
                if (record.mainClass == null || record.mainClass.getModule() != handler.getModule()) continue;
                ModContainer mod = Loader.instance().getIndexedModList().get(record.legacyId);
                if (mod != null) return mod;
            }
            return Loader.instance().getMinecraftModContainer();
        }
    };

    @Override
    public void invoke(Event event) {
        view.invoker().accept(event);
    }

    public EventPriority getPriority() {
        return priority;
    }

    /** The object whose method this is (a {@link Class} for static handlers). */
    public Object mcc$owner() {
        return view.owner();
    }

    @Override
    public String toString() {
        return "ASM: " + view.owner() + " " + view.name();
    }
}
