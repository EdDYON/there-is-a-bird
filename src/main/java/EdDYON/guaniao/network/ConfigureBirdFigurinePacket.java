package EdDYON.guaniao.network;

import EdDYON.guaniao.content.figurine.BirdFigurineBlockEntity;
import EdDYON.guaniao.content.figurine.BirdFigurineData;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record ConfigureBirdFigurinePacket(BlockPos pos, BirdFigurineData data) {
    public static void encode(ConfigureBirdFigurinePacket packet, FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeNbt(packet.data.write());
    }
    public static ConfigureBirdFigurinePacket decode(FriendlyByteBuf buffer) {
        return new ConfigureBirdFigurinePacket(buffer.readBlockPos(),
                BirdFigurineData.read(buffer.readNbt()));
    }
    public static void handle(ConfigureBirdFigurinePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !player.serverLevel().hasChunkAt(packet.pos)) return;
            if (player.serverLevel().getBlockEntity(packet.pos) instanceof BirdFigurineBlockEntity bird
                    && !bird.configure(player, packet.data))
                player.displayClientMessage(Component.translatable("message.guaniao.figurine.cannot_apply"), true);
        });
        context.setPacketHandled(true);
    }
}
