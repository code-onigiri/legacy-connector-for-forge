package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionInstance;
import legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger;
import legacyconnector.v1_12_2.net.minecraft.advancements.PlayerAdvancements;

/**
 * The legacy listeners of a vanilla trigger, by player (the modern player's advancements, which outlive the short-lived legacy views). A vanilla
 * trigger keeps them for the instances a mod built itself (a subclass with its own test, {@code BuiltAdvancements1122}); the modern trigger's firing asks
 * them ({@link #fire}), matching every listener before any is granted, as 1.12 did.
 */
public final class LegacyListeners1122<T extends ICriterionInstance> {
    private static final Set<String> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Map<net.minecraft.server.PlayerAdvancements, Set<ICriterionTrigger.Listener<T>>> byPlayer = new WeakHashMap<>();
    private volatile boolean any;

    public void add(PlayerAdvancements advancements, ICriterionTrigger.Listener<T> listener) {
        var key = advancements == null ? null : advancements.mcc$modern();
        if (key == null || listener == null) return;
        synchronized (byPlayer) {
            byPlayer.computeIfAbsent(key, k -> new HashSet<>()).add(listener);
            any = true;
        }
    }

    public void remove(PlayerAdvancements advancements, ICriterionTrigger.Listener<T> listener) {
        var key = advancements == null ? null : advancements.mcc$modern();
        if (key == null) return;
        synchronized (byPlayer) {
            var set = byPlayer.get(key);
            if (set != null && set.remove(listener) && set.isEmpty()) byPlayer.remove(key);
            any = !byPlayer.isEmpty();
        }
    }

    public void removeAll(PlayerAdvancements advancements) {
        var key = advancements == null ? null : advancements.mcc$modern();
        if (key == null) return;
        synchronized (byPlayer) {
            byPlayer.remove(key);
            any = !byPlayer.isEmpty();
        }
    }

    /** Whether no player has a legacy listener (the modern trigger's firing then costs one read). */
    public boolean isEmpty() {
        return !any;
    }

    /** The legacy listeners of this player's advancements. */
    public List<ICriterionTrigger.Listener<T>> of(net.minecraft.server.PlayerAdvancements advancements) {
        synchronized (byPlayer) {
            var set = byPlayer.get(advancements);
            return set == null ? List.of() : List.copyOf(set);
        }
    }

    /** The modern trigger fired for this player: every legacy listener whose instance passes the test is granted, once all are matched. */
    public void fire(net.minecraft.server.level.ServerPlayer player, Predicate<T> test) {
        if (player == null || !any) return;
        var listeners = of(player.getAdvancements());
        if (listeners.isEmpty()) return;
        if (!(dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(player)
                instanceof legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP legacy)) return;
        var advancements = new PlayerAdvancements(legacy, player.getAdvancements());
        List<ICriterionTrigger.Listener<T>> matched = new ArrayList<>();
        for (var listener : listeners) {
            try {
                if (test.test(listener.getCriterionInstance())) matched.add(listener);
            } catch (Throwable failure) {
                report(failure);
            }
        }
        for (var listener : matched) {
            try {
                listener.grantCriterion(advancements);
            } catch (Throwable failure) {
                report(failure);
            }
        }
    }

    private static void report(Throwable failure) {
        if (failure instanceof VirtualMachineError fatal) throw fatal;
        if (REPORTED.add(failure.getClass().getName()))
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Advancements1122").warn("A legacy criterion failed", failure);
    }
}
