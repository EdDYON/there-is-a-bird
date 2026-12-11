package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.world.*;
import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A short, renewable vanilla slow-fall effect while descending through a basin's open air. */
@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID)
public final class AvianBasinEvents {
    private static final Set<ServerPlayer> CARRIED=Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerPlayer,Double> PREVIOUS_Y=new WeakHashMap<>();
    private AvianBasinEvents(){}
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.player instanceof ServerPlayer player)||player.tickCount%5!=0)return;
        double previous=PREVIOUS_Y.getOrDefault(player,player.getY());PREVIOUS_Y.put(player,player.getY());
        if(player.isSpectator()||player.getAbilities().flying||player.isFallFlying()||player.isPassenger()||player.onGround()||player.isInWater()){
            CARRIED.remove(player);return;
        }
        var level=player.serverLevel();var column=AvianBasinTerrain.column(level,player.getBlockX(),player.getBlockZ());
        if(column.weight()<.9||player.getY()<column.height()+2){CARRIED.remove(player);return;}
        boolean active=CARRIED.contains(player);
        if(!active&&(player.getDeltaMovement().y<-.02||player.getY()<previous-.05)&&Math.abs(player.getY()-AvianBasinShape.CLOUD_Y)<=14&&level.canSeeSky(player.blockPosition())){
            CARRIED.add(player);active=true;
        }
        if(active){
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,60,0,true,true,true));player.fallDistance=0;
            if(player.tickCount%15==0)level.sendParticles(ParticleTypes.CLOUD,player.getX(),player.getY()+.2,player.getZ(),2,.35,.08,.35,.004);
        }
    }
}
