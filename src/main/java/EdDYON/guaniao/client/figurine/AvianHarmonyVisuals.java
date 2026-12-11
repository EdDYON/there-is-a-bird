package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.AvianSculptureData;
import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** Authored stone villagers and the existing bird meshes share one matte Minecraft stone surface. */
public final class AvianHarmonyVisuals {
    private static JsonArray poses;
    private static final String[] SPECIES={"sparrow","java_sparrow","long_tailed_tit","cockatiel"};
    public static final float SCALE=EdDYON.guaniao.content.figurine.AvianHarmonyBlock.MODEL_SCALE;
    private AvianHarmonyVisuals(){}
    public static void clear(){poses=null;}
    public static JsonObject pose(int index){
        if(poses==null)try(var reader=Minecraft.getInstance().getResourceManager().getResourceOrThrow(new ResourceLocation("guaniao","sculpture/harmony.json")).openAsReader()){
            poses=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("poses");
        }catch(IOException e){throw new IllegalStateException("Cannot load bird and villager stone compositions",e);}
        return poses.get(Math.floorMod(index,4)).getAsJsonObject();
    }
    public static String species(int pose){return SPECIES[Math.floorMod(pose,4)];}
    public static void renderStatic(Object owner,int index,PoseStack stack,MultiBufferSource buffers,int light,int overlay){
        if(!AvianStaticMeshCache.draw(owner,pose(index),null,null,light,overlay,stack,buffers,
                out->render(index,new PoseStack(),type->out,light,overlay)))render(index,stack,buffers,light,overlay);
    }
    public static double[] footAnchor(AvianSculptureVisuals.Mesh mesh){
        double[] b={Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY};
        for(int q=0;q<mesh.patches().length;q++){
            var region=AvianSculpturePalette.region(mesh.patches()[q].bone());if(region!=AvianSculpturePalette.Region.FOOT)continue;
            for(int n=0;n<4;n++)for(int d=0;d<3;d++){double v=mesh.vertices()[q*32+n*8+d];b[d]=Math.min(b[d],v);b[d+3]=Math.max(b[d+3],v);}
        }
        return Double.isFinite(b[1])?new double[]{(b[0]+b[3])*.5,b[1],(b[2]+b[5])*.5}:new double[]{0,mesh.bounds()[1],0};
    }
    public static void render(int index,PoseStack stack,MultiBufferSource buffers,int light,int overlay){
        var profile=pose(index);stack.pushPose();stack.scale(SCALE,SCALE,SCALE);
        for(var value:profile.getAsJsonArray("cubes")){
            var cube=value.getAsJsonObject();stack.pushPose();
            if(cube.has("rotation")){
                var origin=cube.getAsJsonArray("origin");stack.translate(origin.get(0).getAsDouble(),origin.get(1).getAsDouble(),origin.get(2).getAsDouble());
                var rot=cube.getAsJsonArray("rotation");stack.mulPose(Axis.ZP.rotationDegrees(rot.get(2).getAsFloat()));stack.mulPose(Axis.YP.rotationDegrees(rot.get(1).getAsFloat()));stack.mulPose(Axis.XP.rotationDegrees(rot.get(0).getAsFloat()));
                stack.translate(-origin.get(0).getAsDouble(),-origin.get(1).getAsDouble(),-origin.get(2).getAsDouble());
            }
            box(cube.getAsJsonArray("from"),cube.getAsJsonArray("to"),stack,buffers,light,overlay,cube.has("shade")?cube.get("shade").getAsFloat():1);stack.popPose();
        }
        var anchor=profile.getAsJsonArray("bird");var data=new AvianSculptureData("stone",0,8,0,1,species(index));var mesh=AvianSculptureVisuals.mesh(data);double scale=anchor.get(3).getAsDouble()/8,foot[]=footAnchor(mesh);
        float pitch=profile.has("bird_pitch")?profile.get("bird_pitch").getAsFloat():0;double lift=0;
        if(pitch!=0){
            double floor=Double.POSITIVE_INFINITY,sin=Math.sin(Math.toRadians(pitch)),cos=Math.cos(Math.toRadians(pitch));
            for(int q=0;q<mesh.patches().length;q++)if(AvianSculpturePalette.region(mesh.patches()[q].bone())==AvianSculpturePalette.Region.FOOT)
                for(int n=0;n<4;n++){int at=q*32+n*8;floor=Math.min(floor,(mesh.vertices()[at+1]-foot[1])*cos-(mesh.vertices()[at+2]-foot[2])*sin);}
            if(Double.isFinite(floor))lift=-floor*scale;
        }
        stack.pushPose();stack.translate(anchor.get(0).getAsDouble(),anchor.get(1).getAsDouble()+lift,anchor.get(2).getAsDouble());stack.mulPose(Axis.YP.rotationDegrees(anchor.get(4).getAsFloat()));stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.scale((float)scale,(float)scale,(float)scale);stack.translate(-foot[0],-foot[1],-foot[2]);AvianSculptureVisuals.renderStoneBird(data,stack,buffers,light,overlay);stack.popPose();stack.popPose();
    }
    private static void box(JsonArray from,JsonArray to,PoseStack stack,MultiBufferSource buffers,int light,int overlay,float shade){
        float x=from.get(0).getAsFloat(),y=from.get(1).getAsFloat(),z=from.get(2).getAsFloat(),a=to.get(0).getAsFloat(),b=to.get(1).getAsFloat(),c=to.get(2).getAsFloat();
        float[][] faces={{a,y,z,x,y,z,x,b,z,a,b,z,0,0,-1},{x,y,c,a,y,c,a,b,c,x,b,c,0,0,1},{x,y,z,x,y,c,x,b,c,x,b,z,-1,0,0},{a,y,c,a,y,z,a,b,z,a,b,c,1,0,0},{x,b,c,a,b,c,a,b,z,x,b,z,0,1,0},{x,y,z,a,y,z,a,y,c,x,y,c,0,-1,0}};
        var sprite=Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(AvianSculpturePalette.Swatch.STONE.texture);
        var out=buffers.getBuffer(AvianSculptureRenderType.STONE);
        for(float[] f:faces){
            var p=new Vector3f(f[0],f[1],f[2]);var u=new Vector3f(f[3]-f[0],f[4]-f[1],f[5]-f[2]);var v=new Vector3f(f[9]-f[0],f[10]-f[1],f[11]-f[2]);
            float width=u.length(),height=v.length();int nu=(int)Math.ceil(width),nv=(int)Math.ceil(height);var normal=new Vector3f(f[12],f[13],f[14]);stack.last().normal().transform(normal).normalize();
            for(int i=0;i<nu;i++)for(int j=0;j<nv;j++){
                float u0=i/width,u1=Math.min(i+1,width)/width,v0=j/height,v1=Math.min(j+1,height)/height;
                for(float[] uv:new float[][]{{u0,v0,0,0},{u1,v0,(u1-u0)*width,0},{u1,v1,(u1-u0)*width,(v1-v0)*height},{u0,v1,0,(v1-v0)*height}}){
                    var pos=new Vector3f(p).add(new Vector3f(u).mul(uv[0])).add(new Vector3f(v).mul(uv[1]));
                    out.vertex(stack.last().pose(),pos.x,pos.y,pos.z).color((int)(231*shade),(int)(225*shade),(int)(210*shade),255).uv(sprite.getU((.001F+uv[2]*.998F)*16),sprite.getV((.001F+uv[3]*.998F)*16)).overlayCoords(overlay).uv2(light).normal(normal.x,normal.y,normal.z).endVertex();
                }
            }
        }
    }
}
