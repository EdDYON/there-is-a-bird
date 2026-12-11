package EdDYON.guaniao.client.forest;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.world.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.multiplayer.ClientLevel;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Bounded, local cloud volumes using vanilla shaders and already-loaded biome columns. */
@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID,value=Dist.CLIENT)
public final class AvianBasinClouds extends RenderType {
    private static final RenderType CLOUDS=create("guaniao_basin_clouds",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,262144,false,true,
            CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE).setOutputState(MAIN_TARGET).createCompositeState(false));
    private static final BufferBuilder BUILDER=new BufferBuilder(262144);
    private static VertexBuffer mesh;
    private static ClientLevel cachedLevel;
    private static long builtTick;
    private static int cachedRadius,cachedLayers,cachedCells,cachedVertices;
    private static double originX,originZ,builtDrift,builtEyeX,builtEyeY,builtEyeZ;
    private static int lastCells,lastVertices;
    private AvianBasinClouds(){super("guaniao_basin_cloud_internal",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
    public static int lastCells(){return lastCells;}public static int lastVertices(){return lastVertices;}
    public static double density(double x,double z){return .51+.22*Math.sin(x/93+z/121)+.18*Math.cos(z/73-x/141)+.10*Math.sin(x/37-z/59);}
    public static float fog(){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.options.cloudStatus().get()==CloudStatus.OFF)return 0;
        var eye=mc.gameRenderer.getMainCamera().getPosition();var at=BlockPos.containing(eye);
        if(!mc.level.hasChunkAt(at)||!mc.level.getBiome(at).is(AvianForestClimate.BIOME))return 0;
        double drift=(mc.level.getGameTime()%240000)*.018;
        double cover=AvianBasinShape.smooth(.22,.52,density(eye.x-drift,eye.z));
        return (float)(cover*(1-AvianBasinShape.smooth(5,18,Math.abs(eye.y-92))));
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_WEATHER)return;lastCells=lastVertices=0;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.options.cloudStatus().get()==CloudStatus.OFF){clear();return;}
        if(cachedLevel!=null&&cachedLevel!=mc.level)clear();
        var eye=event.getCamera().getPosition();if(eye.y<-8||eye.y>280)return;
        int radius=Math.min(320,Math.max(96,mc.options.renderDistance().get()*16-16));
        int layers=mc.options.cloudStatus().get()==CloudStatus.FAST?2:3;
        long tick=mc.level.getGameTime();double drift=((tick%240000)+event.getPartialTick())*.018;
        // Distances (rather than viewing direction) determine transparent-quad order. Rebuild
        // only as the local cloud neighbourhood changes; ordinary camera turns reuse the mesh.
        if(cachedLevel!=mc.level||tick<builtTick||tick-builtTick>=6||radius!=cachedRadius||layers!=cachedLayers
                ||Math.hypot(eye.x-builtEyeX,eye.z-builtEyeZ)>1.5||Math.abs(eye.y-builtEyeY)>1.5||drift<builtDrift){
            rebuild(mc.level,eye.x,eye.y,eye.z,radius,layers,tick,drift);
        }
        lastCells=cachedCells;lastVertices=cachedVertices;if(lastVertices==0||mesh==null)return;
        float daylight=.25F+.75F*mc.level.getSkyDarken(event.getPartialTick());
        var color=RenderSystem.getShaderColor();float r=color[0],g=color[1],b=color[2],a=color[3];
        CLOUDS.setupRenderState();
        try{
            RenderSystem.setShaderColor(r*daylight,g*daylight,b*daylight,a);
            var shader=RenderSystem.getShader();if(shader==null)return;
            // AFTER_WEATHER already includes camera rotation. Translate the locally stored
            // world geometry once; smooth wind motion needs no vertex upload between rebuilds.
            var matrix=new Matrix4f(RenderSystem.getModelViewMatrix()).translate(
                    (float)(originX+drift-builtDrift-eye.x),(float)(AvianBasinShape.CLOUD_Y-eye.y),(float)(originZ-eye.z));
            mesh.bind();mesh.drawWithShader(matrix,event.getProjectionMatrix(),shader);
        }finally{RenderSystem.setShaderColor(r,g,b,a);VertexBuffer.unbind();BufferUploader.reset();CLOUDS.clearRenderState();}
    }
    private static void rebuild(ClientLevel level,double eyeX,double eyeY,double eyeZ,int radius,int layers,long tick,double drift){
        originX=Math.floor(eyeX/24)*24;originZ=Math.floor(eyeZ/24)*24;builtDrift=drift;
        builtEyeX=eyeX;builtEyeY=eyeY;builtEyeZ=eyeZ;builtTick=tick;cachedLevel=level;cachedRadius=radius;cachedLayers=layers;
        lastCells=lastVertices=0;BUILDER.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        var at=new BlockPos.MutableBlockPos();
        for(int layer=0;layer<layers;layer++){
            double wind=drift+layer*6;
            for(int gx=Mth.floor((eyeX-radius-wind)/24);gx<=Mth.floor((eyeX+radius-wind)/24);gx++)for(int gz=Mth.floor((eyeZ-radius)/24);gz<=Mth.floor((eyeZ+radius)/24);gz++){
                double x=gx*24+wind,z=gz*24,distance=Math.hypot(x+12-eyeX,z+12-eyeZ);
                if(distance>=radius)continue;
                at.set(Mth.floor(x+12),AvianBasinShape.CLOUD_Y,Mth.floor(z+12));
                if(!level.hasChunkAt(at)||!level.getBiome(at).is(AvianForestClimate.BIOME))continue;
                double d=density(gx*24+layer*3,gz*24-layer*4);float alpha=(float)(AvianBasinShape.smooth(.22,.53,d)*(1-AvianBasinShape.smooth(radius*.76,radius,distance))*.63);
                if(alpha<.015)continue;
                double y=-5+layer*4+Math.sin(x/173+z/149)*2.5;
                box(BUILDER,x-originX,y,z-originZ,x+24-originX,y+3+d*5,z+24-originZ,alpha);lastCells++;
                if(layer==0&&d<.35&&Math.floorMod(gx*37+gz*19,23)==0)shaft(BUILDER,x+12-originX,y,z+12-originZ,alpha*.09F);
            }
        }
        BUILDER.setQuadSorting(VertexSorting.byDistance((float)(eyeX-originX),(float)(eyeY-AvianBasinShape.CLOUD_Y),(float)(eyeZ-originZ)));
        var data=BUILDER.end();if(mesh==null)mesh=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        mesh.bind();mesh.upload(data);VertexBuffer.unbind();BufferUploader.reset();cachedCells=lastCells;cachedVertices=lastVertices;
    }
    private static void vertex(VertexConsumer out,double x,double y,double z,float light,float alpha){
        out.vertex(x,y,z).color(light*.91F,light*.95F,light,alpha).endVertex();lastVertices++;
    }
    private static void quad(VertexConsumer out,double x0,double y0,double z0,double x1,double y1,double z1,
                             double x2,double y2,double z2,double x3,double y3,double z3,float light,float alpha){
        vertex(out,x0,y0,z0,light,alpha);vertex(out,x1,y1,z1,light,alpha);vertex(out,x2,y2,z2,light,alpha);vertex(out,x3,y3,z3,light,alpha);
    }
    private static void box(VertexConsumer out,double x,double y,double z,double a,double b,double c,float alpha){
        quad(out,x,b,z,a,b,z,a,b,c,x,b,c,1,alpha);
        quad(out,x,y,c,a,y,c,a,y,z,x,y,z,.82F,alpha);
        quad(out,x,y,z,a,y,z,a,b,z,x,b,z,.9F,alpha*.7F);
        quad(out,a,y,c,x,y,c,x,b,c,a,b,c,.9F,alpha*.7F);
        quad(out,x,y,c,x,y,z,x,b,z,x,b,c,.86F,alpha*.7F);
        quad(out,a,y,z,a,y,c,a,b,c,a,b,z,.86F,alpha*.7F);
    }
    private static void shaft(VertexConsumer out,double x,double y,double z,float alpha){
        for(int side=0;side<2;side++){
            double dx=side==0?5:0,dz=side==0?0:5;
            quad(out,x-dx,y,z-dz,x+dx,y,z+dz,x+dx*2,y-55,z+dz*2,x-dx*2,y-55,z-dz*2,1,alpha);
        }
    }
    private static void clear(){
        if(!RenderSystem.isOnRenderThread()){RenderSystem.recordRenderCall(AvianBasinClouds::clear);return;}
        if(mesh!=null){mesh.close();mesh=null;}cachedLevel=null;cachedCells=cachedVertices=0;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){clear();}
}
