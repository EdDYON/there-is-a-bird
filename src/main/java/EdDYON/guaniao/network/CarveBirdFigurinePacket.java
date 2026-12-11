package EdDYON.guaniao.network;

import EdDYON.guaniao.content.figurine.BirdFigurineBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkEvent;

public record CarveBirdFigurinePacket(BlockPos pos) {
    public static void encode(CarveBirdFigurinePacket packet,FriendlyByteBuf buffer){buffer.writeBlockPos(packet.pos);}
    public static CarveBirdFigurinePacket decode(FriendlyByteBuf buffer){return new CarveBirdFigurinePacket(buffer.readBlockPos());}
    public static void handle(CarveBirdFigurinePacket packet,Supplier<NetworkEvent.Context> supplier){
        var context=supplier.get();context.enqueueWork(()->{
            var player=context.getSender();if(player==null||!player.serverLevel().hasChunkAt(packet.pos))return;
            if(player.pick(player.getBlockReach()+.5,1,false) instanceof BlockHitResult hit&&hit.getBlockPos().equals(packet.pos)
                    &&player.serverLevel().getBlockEntity(packet.pos) instanceof BirdFigurineBlockEntity bird)bird.carve(player);
        });context.setPacketHandled(true);
    }
}
