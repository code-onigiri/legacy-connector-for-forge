package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.EnchantCommand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.Enchantment;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesR8C1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook site (generic, {@code CoremodSitesR8C1122.ENCHANT}): a 1.12.2 coremod takes {@code /enchant} over once the target and the
 * enchantment are read (its hook gets the legacy command, the target, the enchantment, the sender and the arguments). The modern command's
 * {@code enchant} runs the hook per target in its place. A no-op without such a hook.
 */
@CoremodHook
@Mixin(EnchantCommand.class)
public abstract class EnchantCommandHook1122r8CMixin {
    @WrapMethod(method = "enchant", require = 0)
    private static int legacyconnector$coremodR8cEnchant(CommandSourceStack source, Collection<? extends Entity> targets, Holder<Enchantment> enchantment, int level,
            Operation<Integer> original) {
        if (CoremodSitesR8C1122.ENCHANT.listed()) {
            int done = CoremodSitesR8C1122.enchant(source, targets, enchantment, level);
            if (done >= 0) return done;
        }
        return original.call(source, targets, enchantment, level);
    }
}
