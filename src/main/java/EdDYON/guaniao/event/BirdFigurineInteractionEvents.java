package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.fan.FeatherFanItem;
import EdDYON.guaniao.content.figurine.BirdFigurineBlockEntity;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID)
public final class BirdFigurineInteractionEvents {
    @SubscribeEvent public static void menu(PlayerInteractEvent.RightClickBlock event){
        if(event.getEntity().isShiftKeyDown()&&event.getLevel().getBlockEntity(event.getPos()) instanceof BirdFigurineBlockEntity){
            event.setUseBlock(Event.Result.ALLOW);event.setUseItem(Event.Result.DENY);
        }
    }
    @SubscribeEvent public static void protect(PlayerInteractEvent.LeftClickBlock event){
        if(event.getItemStack().getItem() instanceof FeatherFanItem
                &&event.getLevel().getBlockEntity(event.getPos()) instanceof BirdFigurineBlockEntity bird){
            event.setCanceled(true);
            if(!event.getLevel().isClientSide)bird.carve(event.getEntity());
        }
    }
}
