package legacyconnector.v1_12_2.net.minecraft.command;

import java.util.Collections;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment;
import legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;

/**
 * {@code /enchant <player> <enchantment> [level]}: run as the modern command (the enchantment given by its 1.12 number or name). Coremods that
 * take the command over (their hook gets this command, the target, the enchantment, the sender and the arguments) are called from the modern
 * command ({@code CoremodSitesR8C1122.ENCHANT}), so they also run when the command is typed.
 */
public class CommandEnchant extends CommandBase {
    @Override
    public String getName() {
        return "enchant";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "commands.enchant.usage";
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 2) throw new WrongUsageException("commands.enchant.usage");
        Enchantment enchantment;
        try {
            enchantment = Enchantment.getEnchantmentByID(parseInt(args[1], 0));
        } catch (NumberInvalidException e) {
            enchantment = Enchantment.getEnchantmentByLocation(args[1]);
        }
        if (enchantment == null || enchantment.getRegistryName() == null) throw new NumberInvalidException("commands.enchant.notFound", args[1]);
        var m = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (m == null) return;
        String level = args.length > 2 ? " " + parseInt(args[2]) : "";
        m.getCommands().performPrefixedCommand(m.createCommandSourceStack(), "enchant " + args[0] + " " + enchantment.getRegistryName() + level);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos targetPos) {
        if (args.length == 1) {
            var m = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            return m == null ? Collections.emptyList() : getListOfStringsMatchingLastWord(args, m.getPlayerNames());
        }
        if (args.length == 2) return getListOfStringsMatchingLastWord(args, Enchantment.REGISTRY.getKeys());
        return Collections.emptyList();
    }

    @Override
    public boolean isUsernameIndex(String[] args, int index) {
        return index == 0;
    }
}
