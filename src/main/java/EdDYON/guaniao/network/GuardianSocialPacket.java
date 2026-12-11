package EdDYON.guaniao.network;

import EdDYON.guaniao.client.entity.GuardianSocialClient;
import EdDYON.guaniao.content.village.GuardianSocialTimeline;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record GuardianSocialPacket(GuardianSocialTimeline view, boolean end) {
    public static void encode(GuardianSocialPacket packet, FriendlyByteBuf buffer) {
        var v = packet.view;
        buffer.writeUUID(v.keeper()); buffer.writeUUID(v.bird()); buffer.writeEnum(v.kind());
        buffer.writeByte(v.variant()); buffer.writeLong(v.started());
        write(buffer, v.origin()); write(buffer, v.birdStart()); write(buffer, v.landing());
        buffer.writeFloat(v.yaw()); buffer.writeBoolean(packet.end);
    }
    private static void write(FriendlyByteBuf b, Vec3 v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }
    private static Vec3 read(FriendlyByteBuf b) { return new Vec3(b.readDouble(), b.readDouble(), b.readDouble()); }
    public static GuardianSocialPacket decode(FriendlyByteBuf b) {
        return new GuardianSocialPacket(new GuardianSocialTimeline(b.readUUID(), b.readUUID(),
                b.readEnum(GuardianSocialTimeline.Kind.class), Math.min(2, b.readUnsignedByte()), b.readLong(),
                read(b), read(b), read(b), b.readFloat()), b.readBoolean());
    }
    public static void handle(GuardianSocialPacket packet, Supplier<NetworkEvent.Context> supplier) {
        supplier.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> GuardianSocialClient.accept(packet)));
        supplier.get().setPacketHandled(true);
    }
}
