package legacyconnector.v1_12_2.compat.botania;

import io.netty.buffer.ByteBuf;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** 1.12.2's message for a jump in the air: the server forgets how far the player fell. */
public class PacketJump implements IMessage, IMessageHandler<PacketJump, IMessage> {
    @Override
    public void fromBytes(ByteBuf buf) {
    }

    @Override
    public void toBytes(ByteBuf buf) {
    }

    @Override
    public IMessage onMessage(PacketJump message, MessageContext context) {
        EntityPlayerMP player = context.getServerHandler().player;
        if (player.mcc$entity.getServer() != null) player.mcc$entity.getServer().execute(() -> {
            player.mcc$entity.fallDistance = 0F;
            player.addExhaustion(0.3F);
        });
        return null;
    }
}
