package dev.modding.legacyconnector.core.network;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Serverbound legacy packets use the current client connection, if there is one.
 */
public final class LegacyClientPayloads {
    private LegacyClientPayloads() {}

    public static void send(LegacyPayload payload) {
        if (onClient(FMLEnvironment.dist.isClient())) Client.send(payload);
    }

    /** Whether a serverbound send can go anywhere in this distribution. */
    static boolean onClient(boolean clientDist) {
        return clientDist;
    }

    static <T> void dispatch(Supplier<T> connection, Consumer<T> send) {
        T current = connection.get();
        if (current != null) send.accept(current);
    }

    private static final class Client {
        private static void send(LegacyPayload payload) {
            dispatch(() -> net.minecraft.client.Minecraft.getInstance().getConnection(),
                    listener -> LegacyNetwork.sendToServer(payload));
        }
    }
}
