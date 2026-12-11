package EdDYON.guaniao.network;

import EdDYON.guaniao.client.figurine.BirdFigurineScreen;
import EdDYON.guaniao.config.BirdSpecies;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record OpenBirdFigurinePacket(BlockPos pos, List<String> choices) {
    public OpenBirdFigurinePacket {
        pos = pos.immutable();
        choices = choices.stream().filter(id -> BirdSpecies.fromId(id) != null).distinct().limit(6).toList();
    }
    public static void encode(OpenBirdFigurinePacket packet, FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeVarInt(packet.choices.size());
        packet.choices.forEach(id -> buffer.writeUtf(id, 64));
    }
    public static OpenBirdFigurinePacket decode(FriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        int count = buffer.readVarInt();
        if (count < 0 || count > 6) throw new IllegalArgumentException("Invalid figurine photo choices");
        List<String> choices = new ArrayList<>();
        for (int i = 0; i < count; i++) choices.add(buffer.readUtf(64));
        return new OpenBirdFigurinePacket(pos, choices);
    }
    public static void handle(OpenBirdFigurinePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> BirdFigurineScreen.open(packet.pos, packet.choices)));
        context.setPacketHandled(true);
    }
}
