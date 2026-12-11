package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.fan.FeatherFanItem;
import EdDYON.guaniao.content.figurine.BirdFigurineBlockEntity;
import EdDYON.guaniao.network.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID,value=Dist.CLIENT)
public final class BirdFigurineInteractionEvents {
    @SubscribeEvent public static void attack(InputEvent.InteractionKeyMappingTriggered event){
        var mc=Minecraft.getInstance();
        if(!event.isAttack()||mc.screen!=null||mc.player==null||mc.level==null
                ||!(mc.player.getMainHandItem().getItem() instanceof FeatherFanItem)
                ||!(mc.hitResult instanceof BlockHitResult hit)
                ||!(mc.level.getBlockEntity(hit.getBlockPos()) instanceof BirdFigurineBlockEntity bird))return;
        event.setCanceled(true);event.setSwingHand(true);
        if(bird.data().blank())GuaniaoNetwork.sendToServer(new CarveBirdFigurinePacket(hit.getBlockPos()));
    }
}
