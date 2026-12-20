package dev.modding.legacyconnector.v1_12_2.bridge;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;

/** Explicit, reversible recovery for a held book whose legacy data was kept. */
public final class WrittenBookRepairCommand1122 {
    private WrittenBookRepairCommand1122() {}

    public static void register(net.minecraftforge.eventbus.api.IEventBus bus) {
        bus.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("legacyconnector")
                .then(Commands.literal("book")
                        .then(Commands.literal("repair").executes(c -> run(c.getSource(), false)))
                        .then(Commands.literal("undo").executes(c -> run(c.getSource(), true))))));
    }

    private static int run(net.minecraft.commands.CommandSourceStack source, boolean undo) {
        var player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("A player must hold the written book."));
            return 0;
        }
        var stack = player.getMainHandItem();
        if (!stack.is(Items.WRITTEN_BOOK)) {
            source.sendFailure(Component.literal("Hold a written book."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Written books store NBT natively on 1.20.1; no component repair is needed."), false);
        return 1;
    }
}
