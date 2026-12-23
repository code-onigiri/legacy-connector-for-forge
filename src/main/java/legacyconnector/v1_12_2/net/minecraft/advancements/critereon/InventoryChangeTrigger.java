package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger;
import legacyconnector.v1_12_2.net.minecraft.advancements.PlayerAdvancements;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/**
 * Vanilla's inventory_changed trigger. Firing it fires the game's trigger (whose listeners are the game's advancements); its instances test
 * a player inventory (occupied, full and empty slot counts and items that must be in it) as 1.12 did.
 */
public class InventoryChangeTrigger implements ICriterionTrigger<InventoryChangeTrigger.Instance> {
    private static final ResourceLocation ID = new ResourceLocation("inventory_changed");
    // Key by the native object, not the short-lived legacy wrapper returned by getAdvancements().
    private static final java.util.Set<String> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<net.minecraft.server.level.ServerPlayer> SUPPRESS_NATIVE = new ThreadLocal<>();
    private final java.util.Map<net.minecraft.server.PlayerAdvancements, java.util.Set<ICriterionTrigger.Listener<Instance>>> byPlayer =
            new java.util.WeakHashMap<>();

    /**
     * 1.12's {@code listeners} field (the listeners of each player's advancements): a snapshot of the legacy listeners, by the legacy view of each
     * player's advancements. Changing it changes nothing (addListener and removeListener do).
     */
    public static java.util.Map<PlayerAdvancements, Listeners> mcc$get$listeners(InventoryChangeTrigger trigger) {
        java.util.Map<PlayerAdvancements, Listeners> out = new java.util.LinkedHashMap<>();
        synchronized (trigger.byPlayer) {
            for (var e : trigger.byPlayer.entrySet()) {
                var player = ((dev.modding.legacyconnector.mixin.PlayerAdvancementsPlayerAccess) e.getKey()).legacyconnector$player();
                if (player == null || !(dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(player)
                        instanceof legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP legacy)) continue;
                var advancements = new PlayerAdvancements(legacy, e.getKey());
                Listeners listeners = new Listeners(advancements);
                listeners.listeners.addAll(e.getValue());
                out.put(advancements, listeners);
            }
        }
        return out;
    }

    /** 1.12's listeners of one player's advancements (what {@link #mcc$get$listeners} gives). */
    public static class Listeners {
        public final PlayerAdvancements playerAdvancements;
        public final java.util.Set<ICriterionTrigger.Listener<Instance>> listeners = new java.util.HashSet<>();

        public Listeners(PlayerAdvancements playerAdvancementsIn) {
            this.playerAdvancements = playerAdvancementsIn;
        }

        public boolean isEmpty() {
            return listeners.isEmpty();
        }

        public void add(ICriterionTrigger.Listener<Instance> listener) {
            listeners.add(listener);
        }

        public void remove(ICriterionTrigger.Listener<Instance> listener) {
            listeners.remove(listener);
        }
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void addListener(PlayerAdvancements playerAdvancementsIn, ICriterionTrigger.Listener<Instance> listener) {
        var key = playerAdvancementsIn == null ? null : playerAdvancementsIn.mcc$modern();
        if (key == null || listener == null) return;
        synchronized (byPlayer) { byPlayer.computeIfAbsent(key, k -> new java.util.HashSet<>()).add(listener); }
    }

    @Override
    public void removeListener(PlayerAdvancements playerAdvancementsIn, ICriterionTrigger.Listener<Instance> listener) {
        var key = playerAdvancementsIn == null ? null : playerAdvancementsIn.mcc$modern();
        if (key == null) return;
        synchronized (byPlayer) {
            var set = byPlayer.get(key);
            if (set != null && set.remove(listener) && set.isEmpty()) byPlayer.remove(key);
        }
    }

    @Override
    public void removeAllListeners(PlayerAdvancements playerAdvancementsIn) {
        var key = playerAdvancementsIn == null ? null : playerAdvancementsIn.mcc$modern();
        if (key != null) synchronized (byPlayer) { byPlayer.remove(key); }
    }

    @Override
    public Instance deserializeInstance(com.google.gson.JsonObject json, com.google.gson.JsonDeserializationContext context) {
        for (String key : json.keySet()) {
            if (!key.equals("slots") && !key.equals("items")) throw new com.google.gson.JsonSyntaxException("Unsupported inventory condition " + key);
        }
        com.google.gson.JsonObject slots = json.has("slots") ? json.getAsJsonObject("slots") : new com.google.gson.JsonObject();
        for (String key : slots.keySet()) {
            if (!key.equals("occupied") && !key.equals("full") && !key.equals("empty"))
                throw new com.google.gson.JsonSyntaxException("Unsupported inventory slot condition " + key);
        }
        // the conditions as read (a hook that rebuilds the advancement writes them back as they were)
        return (Instance) new Instance(MinMaxBounds.deserialize(slots.get("occupied")), MinMaxBounds.deserialize(slots.get("full")),
                MinMaxBounds.deserialize(slots.get("empty")), ItemPredicate.deserializeArray(json.get("items"))).mcc$with(json);
    }

    public void trigger(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP player,
            legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer inventory) {
        var sp = player == null ? null : player.mcc$serverPlayer();
        if (sp == null || inventory == null || inventory.player == null || inventory.player.mcc$player() == null) return;
        triggerListeners(player.getAdvancements(), inventory);
        var modernInventory = inventory.player.mcc$player().getInventory();
        // 1.12 re-evaluates the complete inventory. 1.20.1 optimizes one-item predicates by testing
        // only the changed stack, which the legacy two-argument API does not provide.
        forEachCandidate(modernInventory, stack -> {
            var previous = SUPPRESS_NATIVE.get();
            SUPPRESS_NATIVE.set(sp);
            try {
                net.minecraft.advancements.CriteriaTriggers.INVENTORY_CHANGED.trigger(sp, modernInventory, stack);
            } finally {
                if (previous == null) SUPPRESS_NATIVE.remove();
                else SUPPRESS_NATIVE.set(previous);
            }
        });
    }

    /** Re-evaluate legacy listeners against the supplied native inventory without re-firing its trigger. */
    public void mcc$nativeInventoryChanged(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.entity.player.Inventory inventory) {
        if (player == null || inventory == null) return;
        if (SUPPRESS_NATIVE.get() == player) {
            // Consume only this forwarded invocation; nested genuine changes still reach listeners.
            SUPPRESS_NATIVE.remove();
            return;
        }
        synchronized (byPlayer) {
            var set = byPlayer.get(player.getAdvancements());
            if (set == null || set.isEmpty()) return;
        }
        var wrapped = dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(player);
        if (!(wrapped instanceof legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP legacy)) return;
        java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> stacks = new java.util.ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++)
            stacks.add(dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(inventory.getItem(i)));
        triggerListeners(legacy.getAdvancements(), legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer.mcc$get$inventory(legacy),
                new InventorySnapshot(stacks));
    }

    void triggerListeners(PlayerAdvancements advancements, legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer inventory) {
        java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> stacks = new java.util.ArrayList<>();
        for (int i = 0; i < inventory.getSizeInventory(); i++) stacks.add(inventory.getStackInSlot(i));
        triggerListeners(advancements, inventory, new InventorySnapshot(stacks));
    }

    /** A mod's subclass of the instance (its own {@code test(InventoryPlayer)}) is asked with the player's inventory, vanilla's with the snapshot. */
    private void triggerListeners(PlayerAdvancements advancements, legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer legacyInventory,
            InventorySnapshot inventory) {
        java.util.List<ICriterionTrigger.Listener<Instance>> snapshot;
        synchronized (byPlayer) {
            var set = byPlayer.get(advancements.mcc$modern());
            snapshot = set == null ? java.util.List.of() : java.util.List.copyOf(set);
        }
        java.util.List<ICriterionTrigger.Listener<Instance>> matched = new java.util.ArrayList<>();
        for (var listener : snapshot) {
            try {
                Instance instance = listener.getCriterionInstance();
                boolean met = instance.getClass() != Instance.class && legacyInventory != null ? instance.test(legacyInventory) : instance.test(inventory);
                if (met) matched.add(listener);
            } catch (Throwable failure) {
                reportFailure(failure);
            }
        }
        for (var listener : matched) {
            try { listener.grantCriterion(advancements); }
            catch (Throwable failure) { reportFailure(failure); }
        }
    }

    private static final class InventorySnapshot {
        final java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> present = new java.util.ArrayList<>();
        int full, empty;
        InventorySnapshot(java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> stacks) {
            for (var stack : stacks) {
                if (stack == null || stack.isEmpty()) empty++;
                else {
                    present.add(stack);
                    if (stack.getCount() >= stack.getMaxStackSize()) full++;
                }
            }
        }
    }

    private static void reportFailure(Throwable failure) {
        if (failure instanceof VirtualMachineError fatal) throw fatal;
        if (failure instanceof ThreadDeath fatal) throw fatal;
        if (REPORTED.add(failure.getClass().getName()))
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Advancements1122").warn("Legacy inventory criterion failed", failure);
    }

    static void forEachCandidate(net.minecraft.world.entity.player.Inventory inventory,
            java.util.function.Consumer<net.minecraft.world.item.ItemStack> trigger) {
        java.util.List<net.minecraft.world.item.ItemStack> candidates = new java.util.ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var stack = inventory.getItem(i);
            if (!stack.isEmpty()) candidates.add(stack.copy());
        }
        if (candidates.isEmpty()) candidates.add(net.minecraft.world.item.ItemStack.EMPTY);
        candidates.forEach(trigger);
    }

    public static class Instance extends AbstractCriterionInstance {
        private final MinMaxBounds occupied;
        private final MinMaxBounds full;
        private final MinMaxBounds empty;
        private final ItemPredicate[] items;

        public Instance(MinMaxBounds occupied, MinMaxBounds full, MinMaxBounds empty, ItemPredicate[] items) {
            super(ID);
            this.occupied = occupied;
            this.full = full;
            this.empty = empty;
            this.items = items;
            com.google.gson.JsonObject slots = dev.modding.legacyconnector.v1_12_2.advancement.LegacyJson1122.obj("occupied", occupied, "full", full, "empty", empty);
            mcc$with(dev.modding.legacyconnector.v1_12_2.advancement.LegacyJson1122.obj("slots", slots.size() == 0 ? null : slots, "items", items == null || items.length == 0 ? null : items));
        }

        /** Whether the inventory meets the slot counts and holds every listed item. */
        public boolean test(legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer inventory) {
            java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> stacks = new java.util.ArrayList<>();
            for (int i = 0; i < inventory.getSizeInventory(); i++) stacks.add(inventory.getStackInSlot(i));
            return test(new InventorySnapshot(stacks));
        }

        private boolean test(InventorySnapshot inventory) {
            if (!full.test(inventory.full) || !empty.test(inventory.empty) || !occupied.test(inventory.present.size())) return false;
            if (items == null || items.length == 0) return true;
            if (inventory.present.isEmpty()) return false;
            if (items.length == 1) {
                for (var stack : inventory.present) if (items[0].test(stack)) return true;
                return false;
            }
            java.util.List<ItemPredicate> missing = new java.util.ArrayList<>(java.util.Arrays.asList(items));
            for (var stack : inventory.present) {
                missing.removeIf(p -> p.test(stack));
                if (missing.isEmpty()) return true;
            }
            return false;
        }
    }
}
