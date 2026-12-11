package EdDYON.guaniao.client.forest;

import EdDYON.guaniao.world.AvianForestClimate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;

/** Soft, local bounced light under thick forest crowns; respects ordinary caves, effects, fluids and night. */
public final class AvianCanopyLight {
    private static ClientLevel world;private static long tick=Long.MIN_VALUE,scanTick;private static BlockPos sampled;
    private static float cover,amount;
    private AvianCanopyLight(){}
    public static float strength(){return amount;}
    public static void update(){
        var mc=Minecraft.getInstance();var level=mc.level;var camera=mc.gameRenderer.getMainCamera();
        if(level==null||level.dimension()!=Level.OVERWORLD||camera.getFluidInCamera()!=FogType.NONE
                ||mc.player!=null&&blockedEffect(mc.player)
                ||camera.getEntity() instanceof LivingEntity living&&blockedEffect(living)){world=null;amount=cover=0;return;}
        if(level!=world){world=level;tick=Long.MIN_VALUE;sampled=null;amount=cover=0;}
        long now=level.getGameTime();if(tick==now)return;tick=now;var at=BlockPos.containing(camera.getPosition());
        if(!level.hasChunkAt(at)||!level.getBiome(at).is(AvianForestClimate.BIOME)){cover=0;sampled=null;}
        else if(sampled==null||sampled.distSqr(at)>9||now-scanTick>=10){sampled=at;scanTick=now;cover=sample(level,at);}
        float daylight=Math.max(0,Mth.cos(level.getTimeOfDay(1)*Mth.TWO_PI));float target=Mth.clamp(cover*3.5F,0,1)*(.20F+.42F*daylight)*(1-level.getRainLevel(1)*.3F);
        amount=Mth.lerp(.18F,amount,target);if(amount<.0001F)amount=0;
    }
    private static boolean blockedEffect(LivingEntity living){return living.hasEffect(MobEffects.BLINDNESS)||living.hasEffect(MobEffects.DARKNESS)||living.hasEffect(MobEffects.NIGHT_VISION);}
    private static float sample(ClientLevel level,BlockPos eye){
        float total=0;int samples=0;
        for(int dx:new int[]{-3,0,3})for(int dz:new int[]{-3,0,3}){
            var column=eye.offset(dx,0,dz);if(!level.hasChunkAt(column))continue;int leaves=0;boolean roof=false;
            for(int y=eye.getY()+1;y<Math.min(level.getMaxBuildHeight(),eye.getY()+129);y++){
                var p=new BlockPos(column.getX(),y,column.getZ());var state=level.getBlockState(p);
                if(state.is(BlockTags.LEAVES))leaves++;else if(!state.is(BlockTags.LOGS)&&state.isSolidRender(level,p)){roof=true;break;}
            }
            if(!roof)total+=Mth.clamp((leaves-3)/7F,0,1);samples++;
        }return samples==0?0:total/samples;
    }
    public static int color(int rgba){
        if(amount<=0)return rgba;int r=rgba&255,g=(rgba>>>8)&255,b=(rgba>>>16)&255;
        r=Math.min(255,Math.round(r+(255-r)*amount));g=Math.min(255,Math.round(g+(255-g)*amount*.98F));b=Math.min(255,Math.round(b+(255-b)*amount*.92F));
        return (rgba&0xff000000)|(b<<16)|(g<<8)|r;
    }
}
