package EdDYON.guaniao.client.entity;

import EdDYON.guaniao.content.village.GuardianSocialScene;
import EdDYON.guaniao.network.GuardianSocialPacket;
import net.minecraft.client.Minecraft;

public final class GuardianSocialClient {
    private GuardianSocialClient() { }
    public static void accept(GuardianSocialPacket packet) {
        var level = Minecraft.getInstance().level;
        if (level != null) GuardianSocialScene.receive(level, packet.view(), packet.end());
    }
}
