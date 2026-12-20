package dev.modding.legacyconnector.v1_12_2.bridge;

import legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemArmor;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.DamageSource;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import legacyconnector.v1_12_2.net.minecraftforge.common.ISpecialArmor;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.TickEvent;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Item;
import org.slf4j.LoggerFactory;

/**
 * What 1.12.2 and Forge did with worn mod armor and the modern game does not: {@code Item.onArmorTick} every player tick (jetpacks, night
 * vision, hazmat suits, quantum armor), {@code ISpecialArmor}'s own damage absorption, and durability loss of armor that is not a modern
 * {@code ArmorItem}.
 */
public final class ArmorBridge1122 {
    /** Forge's armor inventory order: 0 boots .. 3 helmet. */
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    private static int failures;

    private ArmorBridge1122() {}

    static void register(IEventBus bus) {
        bus.addListener((TickEvent.PlayerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) tick(e.player);
        });
        bus.addListener((LivingHurtEvent e) -> {
            var entity = e.getEntity();
            for (var slot : SLOTS) {
                if (legacy(entity, slot) instanceof ISpecialArmor) {
                    float left = absorb(entity, e.getSource(), e.getAmount());
                    if (left <= 0.0F) e.setCanceled(true);
                    else e.setAmount(left);
                    return;
                }
            }
        });
        bus.addListener((LivingDamageEvent e) -> wear(e));
    }

    private static Item legacy(LivingEntity entity, EquipmentSlot slot) {
        var stack = entity.getItemBySlot(slot);
        return !stack.isEmpty() && stack.getItem() instanceof Legacy1122Item i ? i.legacy() : null;
    }

    private static void failed(String what, Throwable e) {
        if (failures++ < 5 || failures % 2000 == 0) LoggerFactory.getLogger("LegacyConnector/Events").error("1.12.2 {} failed ({} so far)", what, failures, e);
    }

    private static void tick(net.minecraft.world.entity.player.Player player) {
        EntityPlayer view = null;
        for (var slot : SLOTS) {
            Item item = legacy(player, slot);
            if (item == null) continue;
            try {
                if (view == null) view = EventBridge1122.player(player);
                if (view == null) return;
                legacyconnector.v1_12_2.net.minecraft.entity.Entity.mcc$ignoreFieldMoves.set(view);
                item.onArmorTick(WorldBridge1122.wrap(player.level()), view, Stacks1122.view(player.getItemBySlot(slot)));
            } catch (RuntimeException | LinkageError e) {
                failed("onArmorTick of " + item.getClass().getName(), e);
            } finally {
                legacyconnector.v1_12_2.net.minecraft.entity.Entity.mcc$ignoreFieldMoves.remove();
            }
        }
        if (view != null) Stacks1122.flushViews();
    }

    private static float absorb(LivingEntity entity, net.minecraft.world.damagesource.DamageSource source, float before) {
        if (before <= 0.0F) return before;
        try {
            if (!(EntityBridge1122.wrap(entity) instanceof EntityLivingBase victim)) return before;
            NonNullList<ItemStack> worn = NonNullList.withSize(4, ItemStack.EMPTY);
            for (int i = 0; i < SLOTS.length; i++) {
                if (legacy(entity, SLOTS[i]) instanceof ISpecialArmor) worn.set(i, Stacks1122.view(entity.getItemBySlot(SLOTS[i])));
            }
            float left = ISpecialArmor.ArmorProperties.applyArmor(victim, worn, DamageSource.mcc$of(source), before);
            Stacks1122.flushViews();
            return Math.max(0.0F, left);
        } catch (RuntimeException | LinkageError e) {
            failed("ISpecialArmor", e);
            return before;
        }
    }

    /** Every worn {@code ItemArmor} of a player loses max(1, damage / 4) durability for a hit armor counts against. */
    private static void wear(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof net.minecraft.world.entity.player.Player player) || player.level().isClientSide()) return;
        if (e.getSource().is(DamageTypeTags.BYPASSES_ARMOR) || e.getAmount() <= 0.0F) return;
        int amount = Math.max(1, (int) (e.getAmount() / 4.0F));
        for (var slot : SLOTS) {
            Item item = legacy(player, slot);
            var stack = player.getItemBySlot(slot);
            if (item instanceof ItemArmor && !(item instanceof ISpecialArmor) && stack.isDamageableItem())
                stack.hurtAndBreak(dev.modding.legacyconnector.v1_7_10.bridge.EventBridge1710.cappedWear(stack, amount), player, p -> p.broadcastBreakEvent(slot));
        }
    }
}
