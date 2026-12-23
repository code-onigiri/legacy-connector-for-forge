package dev.modding.legacyconnector.v1_12_2.entity;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.entity.IMerchant;
import legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityVillager;
import legacyconnector.v1_12_2.net.minecraft.village.MerchantRecipe;
import legacyconnector.v1_12_2.net.minecraft.village.MerchantRecipeList;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.VillagerRegistry;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerCareer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerTrades.ItemListing;
import net.minecraft.world.item.trading.MerchantOffer;
import org.slf4j.LoggerFactory;

/**
 * The trades of the careers of 1.8 to 1.12.2 ({@code VillagerCareer.addTrade}) as modern villager trades (career levels past five join level five).
 * Trades added to a vanilla career go to the modern profession that career became, beside its own; 1.12's own trades of those careers are not added.
 * A villager of a mod's profession has one of its careers ({@link Professions1122#career}), trades that career's list only, and offers, as in
 * those versions, all trades of a level instead of the two vanilla picks.
 */
public final class VillagerTrades1122 {
    private static final int LEVELS = 5;
    /** Villager experience of a trade by level, vanilla's scale: with one point for each trade the second level took ten trades and the fifth 250. */
    private static final int[] EXPERIENCE = {2, 10, 15, 25, 30};

    private VillagerTrades1122() {}

    public static void register(net.minecraftforge.eventbus.api.IEventBus game) {
        game.addListener((net.minecraftforge.event.village.VillagerTradesEvent e) -> {
            for (VillagerRegistry.VillagerProfession profession : VillagerRegistry.mcc$professions()) {
                if (profession.mcc$modern() != e.getType()) continue;
                for (VillagerRegistry.VillagerCareer career : profession.mcc$careers()) {
                    for (int level = 0; level < career.mcc$levels(); level++) {
                        var trades = career.getTrades(level);
                        if (trades == null) continue;
                        int modernLevel = Math.min(5, level + 1);
                        for (EntityVillager.ITradeList trade : trades) {
                            if (!VillagerRegistry.mcc$vanillaTrade(trade)) e.getTrades().get(modernLevel).add(listing(trade));
                        }
                    }
                }
            }
        });
    }

    private static net.minecraft.world.entity.npc.VillagerTrades.ItemListing listing(EntityVillager.ITradeList trade) {
        return (trader, random) -> offer(trade, trader instanceof Villager villager ? villager.getVillagerData().getLevel() : 1, trader, random);
    }

    /** The trades a career unlocks at a modern level (1 to 5). */
    static List<EntityVillager.ITradeList> trades(VillagerCareer career, int level) {
        List<EntityVillager.ITradeList> out = new ArrayList<>();
        for (int i = level - 1; i < (level == LEVELS ? career.mcc$levels() : level); i++) {
            var trades = career.getTrades(i);
            if (trades != null) out.addAll(trades);
        }
        return out;
    }

    /** A modern trade listing that asks the legacy trade list for one trade; it has none for a villager of another career. */
    record CareerTrade(VillagerCareer career, EntityVillager.ITradeList trade, int level) implements ItemListing {
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            if (trader instanceof Villager villager && Professions1122.legacy(villager.getVillagerData().getProfession()) != null) {
                if (Professions1122.career(villager) != career) return null;
                pickedFor(villager).add(trade);
            }
            return offer(trade, level, trader, random);
        }
    }

    /** The trades vanilla has picked for the villager whose offers are being made. */
    private record Picked(WeakReference<Villager> villager, int level, Set<EntityVillager.ITradeList> trades) {}

    private static final ThreadLocal<Picked> PICKED = new ThreadLocal<>();

    private static Set<EntityVillager.ITradeList> pickedFor(Villager villager) {
        int level = villager.getVillagerData().getLevel();
        Picked now = PICKED.get();
        if (now == null || now.level() != level || now.villager().get() != villager) {
            now = new Picked(new WeakReference<>(villager), level, Collections.newSetFromMap(new IdentityHashMap<>()));
            PICKED.set(now);
        }
        return now.trades();
    }

    /** A villager has made the offers of its level: one with a legacy career gets the rest of the level's trades. */
    public static void offersMade(Villager villager) {
        if (villager.level() != null && villager.level().isClientSide()) return;
        VillagerCareer career = Professions1122.career(villager);
        if (career == null || Professions1122.legacy(villager.getVillagerData().getProfession()) == null) return;
        int level = villager.getVillagerData().getLevel();
        Set<EntityVillager.ITradeList> picked = pickedFor(villager);
        PICKED.remove();
        for (var trade : trades(career, Math.max(1, Math.min(LEVELS, level)))) {
            if (picked.contains(trade)) continue;
            MerchantOffer offer = offer(trade, level, villager, villager.getRandom());
            if (offer != null) villager.getOffers().add(offer);
        }
    }

    private static MerchantOffer offer(EntityVillager.ITradeList trade, int level, Entity trader, RandomSource random) {
        try {
            MerchantRecipeList list = new MerchantRecipeList();
            IMerchant merchant = dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(trader) instanceof IMerchant m ? m : null;
            trade.addMerchantRecipe(merchant, list, new java.util.Random(random.nextLong()));
            if (list.isEmpty()) return null;
            MerchantRecipe recipe = list.get(0);
            MerchantOffer made = recipe.mcc$toModern();
            if (made == null || made.getXp() == 0) return made;
            return new MerchantOffer(made.getCostA(), made.getCostB(), made.getResult(), made.getUses(), made.getMaxUses(),
                    EXPERIENCE[Math.max(1, Math.min(LEVELS, level)) - 1], made.getPriceMultiplier());
        } catch (RuntimeException | LinkageError ex) {
            LoggerFactory.getLogger("LegacyConnector/Villagers").debug("A 1.12.2 trade list failed: {}", ex.toString());
            return null;
        }
    }
}
