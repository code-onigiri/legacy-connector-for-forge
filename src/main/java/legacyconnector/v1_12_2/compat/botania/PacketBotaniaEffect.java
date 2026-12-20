package legacyconnector.v1_12_2.compat.botania;

import io.netty.buffer.ByteBuf;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import dev.modding.legacyconnector.compat.botania.BotaniaFills;

/** 1.12.2's message for an effect the server starts. */
public class PacketBotaniaEffect implements IMessage, IMessageHandler<PacketBotaniaEffect, IMessage> {
    public enum EffectType {
        /** The ring around a guardian's arena. */
        ARENA_INDICATOR
    }

    private EffectType type;
    private double x, y, z;
    private int[] args = {};

    public PacketBotaniaEffect() {}

    public PacketBotaniaEffect(EffectType type, double x, double y, double z, int... args) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.z = z;
        this.args = args;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        type = EffectType.values()[buf.readByte()];
        x = buf.readDouble();
        y = buf.readDouble();
        z = buf.readDouble();
        args = new int[buf.readUnsignedByte()];
        for (int i = 0; i < args.length; i++) args[i] = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(type.ordinal());
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeByte(args.length);
        for (int a : args) buf.writeInt(a);
    }

    @Override
    public IMessage onMessage(PacketBotaniaEffect message, MessageContext context) {
        BotaniaFills.onClient(() -> {
            for (int i = 0; i < 360; i += 8) {
                double angle = Math.toRadians(i);
                BotaniaFills.wisp(message.x + 0.5 - Math.cos(angle) * 12, message.y + 0.5, message.z + 0.5 - Math.sin(angle) * 12, 1F, 0F, 1F, 0.5F,
                        (float) (Math.random() - 0.5) * 0.15F, (float) (Math.random() - 0.5) * 0.35F, (float) (Math.random() - 0.5) * 0.15F, 1F);
            }
        });
        return null;
    }
}
