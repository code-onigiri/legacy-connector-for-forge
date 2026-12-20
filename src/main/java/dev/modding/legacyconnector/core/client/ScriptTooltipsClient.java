package dev.modding.legacyconnector.core.client;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import dev.modding.legacyconnector.core.network.LegacyNetwork;
import dev.modding.legacyconnector.core.scripts.ScriptFunctions;
import dev.modding.legacyconnector.core.scripts.ScriptTooltips;
import dev.modding.legacyconnector.core.scripts.TooltipRules;
import org.slf4j.LoggerFactory;

/** The client half of {@link ScriptTooltips}: receives the server's table and applies it to item tooltips. */
public final class ScriptTooltipsClient {
    private static volatile List<TooltipRules.Rule<ItemStack>> rules = List.of();

    private ScriptTooltipsClient() {}

    public static void register() {
        LegacyNetwork.registerReceiver(ScriptTooltips.FAMILY, (payload, context) -> {
            if (!ScriptTooltips.CHANNEL.equals(payload.channel()) || !context.isClientSide()) return;
            byte[] data = payload.data();
            context.enqueueWork(() -> {
                var mc = net.minecraft.client.Minecraft.getInstance();
                RegistryAccess access = mc.level != null ? mc.level.registryAccess() : RegistryAccess.EMPTY;
                receive(data, access);
            });
        });
        // low, as CraftTweaker: the lines other mods add are there to clear, remove and follow
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOW, ScriptTooltipsClient::onTooltip);
    }

    private static void receive(byte[] data, RegistryAccess access) {
        List<TooltipRules.Rule<ItemStack>> out = new ArrayList<>();
        var ops = RegistryOps.create(JsonOps.INSTANCE, access);
        int bad = 0;
        try {
            for (ScriptTooltips.Entry e : ScriptTooltips.decode(data)) {
                Ingredient ingredient;
                try {
                    ingredient = Ingredient.fromJson(JsonParser.parseString(e.ingredient()));
                } catch (RuntimeException ex) {
                    bad++;
                    continue;
                }
                if (ingredient.isEmpty()) {
                    bad++;
                    continue;
                }
                out.add(new TooltipRules.Rule<>(ingredient::test, e.kind(), e.text(), e.info()));
            }
        } catch (RuntimeException e) {
            LoggerFactory.getLogger("LegacyConnector/Scripts").warn("Legacy script tooltips could not be read: {}", e.toString());
        }
        if (bad > 0) LoggerFactory.getLogger("LegacyConnector/Scripts").warn("{} legacy script tooltip(s) name stacks this client does not have", bad);
        rules = List.copyOf(out);
    }

    private static void onTooltip(ItemTooltipEvent event) {
        List<TooltipRules.Rule<ItemStack>> r = rules;
        if (r.isEmpty() || event.getItemStack().isEmpty()) return;
        TooltipRules.apply(r, event.getItemStack(), event.getToolTip(), Screen.hasShiftDown(), ScriptTooltipsClient::line);
    }

    /** A tooltip function's line, from this client's own run of the scripts (none when it did not run them). */
    private static String line(String key, ItemStack stack) {
        ScriptFunctions.Runner runner = ScriptFunctions.clientRunner();
        if (runner == null) return null;
        try {
            return runner.tooltip(key, stack.copy());
        } catch (ScriptFunctions.Unknown e) {
            return null;
        }
    }
}
