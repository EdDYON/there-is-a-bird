package EdDYON.guaniao.client.forest;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.effect.QuietObservationEffect;
import EdDYON.guaniao.content.figurine.AvianAltarBlockEntity;
import EdDYON.guaniao.content.figurine.AvianWingRuneBlock;
import EdDYON.guaniao.registry.GuaniaoParticleTypes;
import EdDYON.guaniao.world.AvianForestClimate;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only atmosphere. All scans are bounded to already loaded chunks; no gameplay entities are spawned. */
@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID,value=Dist.CLIENT)
public final class AvianForestEffects {
    private static ClientLevel world;
    private static float influence;
    private static int ticks,stillTicks;
    private static Vec3 previous;
    private static BlockPos spring;
    private static final List<BlockPos> RUNES=new ArrayList<>();
    private AvianForestEffects(){}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null){reset();return;}
        if(mc.level!=world){reset();world=mc.level;}
        if(mc.isPaused())return;
        ticks++;var camera=mc.gameRenderer.getMainCamera();var eye=camera.getPosition();
        var at=BlockPos.containing(eye);boolean forest=world.hasChunkAt(at)&&world.getBiome(at).is(AvianForestClimate.BIOME);
        influence=Mth.lerp(.035F,influence,forest?1:0);
        var playerPos=mc.player.position();stillTicks=forest&&previous!=null&&playerPos.distanceToSqr(previous)<.001?Math.min(stillTicks+1,240):0;previous=playerPos;
        if(!forest){spring=null;RUNES.clear();return;}
        if(ticks%40==0)findSpring(eye);
        if(spring==null||RUNES.isEmpty()||mc.options.particles().get()==ParticleStatus.MINIMAL)return;
        boolean quiet=QuietObservationEffect.isQuiet(mc.player);float night=night();
        if(ticks%(quiet?12:32)==0&&stillTicks>=(quiet?20:60))mote(eye);
        if(ticks%16==0&&(night>.35F||quiet))mist(eye);
    }
    private static void findSpring(Vec3 eye){
        BlockPos nearest=null;double distance=96*96;int cx=Mth.floor(eye.x)>>4,cz=Mth.floor(eye.z)>>4;
        for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
            if(!world.getChunkSource().hasChunk(cx+dx,cz+dz))continue;
            for(var be:world.getChunk(cx+dx,cz+dz).getBlockEntities().values())if(be instanceof AvianAltarBlockEntity altar&&altar.moonSpring()){
                double d=altar.getBlockPos().distToCenterSqr(eye);if(d<distance&&Math.abs(eye.y-altar.getBlockPos().getY())<35){nearest=altar.getBlockPos();distance=d;}
            }
        }
        if(nearest==null){spring=null;RUNES.clear();return;}
        if(!nearest.equals(spring)||RUNES.isEmpty()||ticks%200==0){
            spring=nearest;RUNES.clear();
            for(int x=-32;x<=32;x++)for(int z=-32;z<=32;z++){
                var p=spring.offset(x,-1,z);if(world.hasChunkAt(p)&&world.getBlockState(p).getBlock() instanceof AvianWingRuneBlock)RUNES.add(p);
            }
        }
    }
    private static BlockPos nearRune(Vec3 eye){
        var rune=RUNES.get(world.random.nextInt(RUNES.size()));return rune.distToCenterSqr(eye)<64*64?rune:null;
    }
    private static void mote(Vec3 eye){
        var p=nearRune(eye);if(p==null)return;
        var random=world.random;world.addParticle(ParticleTypes.GLOW,p.getX()+random.nextDouble(),p.getY()+2.1+random.nextDouble()*.6,p.getZ()+random.nextDouble(),
                (random.nextDouble()-.5)*.012,.012+random.nextDouble()*.016,(random.nextDouble()-.5)*.012);
    }
    private static void mist(Vec3 eye){
        var p=nearRune(eye);if(p==null||!world.getFluidState(p.above()).is(net.minecraft.tags.FluidTags.WATER))return;
        var random=world.random;world.addParticle(GuaniaoParticleTypes.AVIAN_MIST.get(),p.getX()+random.nextDouble()*3-1,p.getY()+2.2+random.nextDouble()*.55,p.getZ()+random.nextDouble()*3-1,
                .008+random.nextDouble()*.005,.0006,(random.nextDouble()-.5)*.004);
    }
    private static float night(){return world==null?0:(1-Mth.cos(world.getTimeOfDay(1)*Mth.TWO_PI))*.5F;}
    private static boolean ordinaryView(ViewportEvent event){
        if(world==null||influence<.01F||event.getCamera().getFluidInCamera()!=FogType.NONE)return false;
        return !(event.getCamera().getEntity() instanceof LivingEntity living
                &&(living.hasEffect(MobEffects.BLINDNESS)||living.hasEffect(MobEffects.DARKNESS)||living.hasEffect(MobEffects.NIGHT_VISION)));
    }
    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor event){
        if(!ordinaryView(event))return;float amount=influence*.22F,night=night();
        event.setRed(Mth.lerp(amount,event.getRed(),Mth.lerp(night,.58F,.11F)));
        event.setGreen(Mth.lerp(amount,event.getGreen(),Mth.lerp(night,.70F,.19F)));
        event.setBlue(Mth.lerp(amount,event.getBlue(),Mth.lerp(night,.67F,.23F)));
        float cloud=AvianBasinClouds.fog();
        event.setRed(Mth.lerp(cloud,event.getRed(),Mth.lerp(night,.83F,.19F)));
        event.setGreen(Mth.lerp(cloud,event.getGreen(),Mth.lerp(night,.88F,.23F)));
        event.setBlue(Mth.lerp(cloud,event.getBlue(),Mth.lerp(night,.93F,.30F)));
    }
    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event){
        if(event.getMode()!=FogRenderer.FogMode.FOG_TERRAIN||!ordinaryView(event))return;
        float low=Mth.clamp((132-(float)event.getCamera().getPosition().y)/60,0,1),amount=influence*low;
        if(amount<.01F)return;
        float cloud=AvianBasinClouds.fog();amount=Math.max(amount,cloud*influence);
        float far=Math.min(event.getFarPlaneDistance(),Mth.lerp(cloud,Mth.lerp(night(),320,256),42));
        event.setFarPlaneDistance(Mth.lerp(amount,event.getFarPlaneDistance(),far));
        event.setNearPlaneDistance(Mth.lerp(amount,event.getNearPlaneDistance(),Mth.lerp(cloud,Math.min(46,far*.2F),2)));event.setCanceled(true);
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){reset();}
    private static void reset(){world=null;influence=0;ticks=stillTicks=0;previous=null;spring=null;RUNES.clear();}
}
