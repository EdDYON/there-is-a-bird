package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.*;
import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** Original mesh and authored animation snapshots. Subdivision changes UV density, never the silhouette. */
public final class AvianSculptureVisuals {
    private static JsonObject profiles;
    private static final Map<String,Rig> RIGS=new HashMap<>();
    private static final Map<AvianSculptureBlockEntity,Appearance> LOOKS=new WeakHashMap<>();
    private static final Map<AvianSculpturePalette.Swatch,net.minecraft.client.renderer.texture.TextureAtlasSprite> SPRITES=new EnumMap<>(AvianSculpturePalette.Swatch.class);
    private static final Map<MeshKey,Mesh> MESHES=new LinkedHashMap<>(64,.75F,true){
        @Override protected boolean removeEldestEntry(Map.Entry<MeshKey,Mesh> entry){return size()>64;}
    };
    private static final Map<AvianSculptureData,Appearance> ITEMS=new LinkedHashMap<>(48,.75F,true){
        @Override protected boolean removeEldestEntry(Map.Entry<AvianSculptureData,Appearance> entry){return size()>48;}
    };
    private static final Map<AvianSculptureBlockEntity,LightSamples> LIGHTS=new WeakHashMap<>();
    private static final Map<AvianSculptureBlockEntity,AvianSculptureSurface> SURFACES=new WeakHashMap<>();
    private record LiveMesh(MeshKey key,Mesh mesh){}
    private static final Map<AvianSculptureBlockEntity,LiveMesh> LIVE_MESHES=new WeakHashMap<>();
    private AvianSculptureVisuals(){}
    public static void clear(){AvianStaticMeshCache.clear();AvianSculptureBlockEntity.invalidateRenderBounds();profiles=null;RIGS.clear();MESHES.clear();LIVE_MESHES.clear();LIGHTS.clear();SURFACES.clear();LOOKS.clear();ITEMS.clear();SPRITES.clear();STONE_ONLY.clear();}
    private static Rig rig(String species){
        if(profiles==null){
            try(var reader=Minecraft.getInstance().getResourceManager().getResourceOrThrow(
                    new ResourceLocation("guaniao","sculpture/poses.json")).openAsReader()){
                profiles=JsonParser.parseReader(reader).getAsJsonObject();
            }catch(IOException e){throw new IllegalStateException("Cannot load authored bird sculpture poses",e);}
        }
        return RIGS.computeIfAbsent(species,id->new Rig(id,profiles.getAsJsonObject(id)));
    }
    private static final class Rig {
        final float[][] originals;final String[][] labels;final float[] reference;
        final Map<String,List<Integer>> referenceFaces=new HashMap<>();
        final double height;final double[] bounds;final Set<String> sockets=new HashSet<>(),gems=new HashSet<>(),paintedEyes=new HashSet<>(),beaks=new HashSet<>();
        Rig(String species,JsonObject profile){
            var poses=profile.getAsJsonArray("poses");
            if(poses.size()!=AvianSculptureData.poseCount(species))throw new IllegalStateException("Sculpture pose count differs: "+species);
            originals=new float[poses.size()][];labels=new String[poses.size()][];
            for(int i=0;i<poses.size();i++){
                var surface=BirdFigurineVisuals.authoredSurface(species,poses.get(i).getAsJsonObject().getAsJsonObject("bones"));
                originals[i]=surface.vertices();labels[i]=surface.bones();
            }
            bounds=extent(originals[0]);height=bounds[4]-bounds[1];
            // Hidden folded/flying wing rigs have different topology. A fully visible reference maps every original face by bone and cube.
            var referenceBones=poses.get(0).getAsJsonObject().getAsJsonObject("bones").deepCopy();
            for(var entry:referenceBones.entrySet()){
                var frame=entry.getValue().getAsJsonObject();
                if(frame.has("scale")&&frame.getAsJsonArray("scale").asList().stream().anyMatch(v->Math.abs(v.getAsFloat())<.000001)){
                    var scale=new JsonArray();scale.add(1);scale.add(1);scale.add(1);frame.add("scale",scale);
                }
            }
            var rest=BirdFigurineVisuals.authoredSurface(species,referenceBones);reference=rest.vertices();
            for(int i=0;i<rest.bones().length;i++)referenceFaces.computeIfAbsent(rest.bones()[i],ignored->new ArrayList<>()).add(i*32);
            profile.getAsJsonArray("eye_sockets").forEach(v->sockets.add(v.getAsString()));
            profile.getAsJsonArray("eye_gems").forEach(v->gems.add(v.getAsString()));
            profile.getAsJsonArray("painted_eyes").forEach(v->paintedEyes.add(v.getAsString()));
            profile.getAsJsonArray("beaks").forEach(v->beaks.add(v.getAsString()));
        }
    }
    private static double[] extent(float[] vertices){
        double[] b={Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY};
        for(int i=0;i<vertices.length;i+=8)for(int d=0;d<3;d++){b[d]=Math.min(b[d],vertices[i+d]);b[d+3]=Math.max(b[d+3],vertices[i+d]);}
        return b;
    }
    public static Mesh mesh(AvianSculptureData data){
        var rig=rig(data.species());int pose=Math.max(0,data.pose());var key=new MeshKey(data.species(),data.size(),pose);
        return MESHES.computeIfAbsent(key,ignored->bake(rig,pose,data.size()));
    }
    private static Mesh liveMesh(AvianSculptureBlockEntity sculpture){
        var data=sculpture.data();var key=new MeshKey(data.species(),data.size(),Math.max(0,data.pose()));var cached=LIVE_MESHES.get(sculpture);
        if(cached==null||!cached.key.equals(key)){cached=new LiveMesh(key,mesh(data));LIVE_MESHES.put(sculpture,cached);}
        return cached.mesh;
    }
    private static Mesh bake(Rig rig,int pose,int size){
        float[] original=rig.originals[pose];var occurrences=new HashMap<String,Integer>();
        double[] b=extent(original);float scale=(float)(size/rig.height),cx=(float)((b[0]+b[3])*.5),cz=(float)((b[2]+b[5])*.5),floor=(float)b[1];
        var details=new HashSet<>(rig.gems);details.addAll(rig.paintedEyes);details.addAll(rig.beaks);
        var planes=AvianSculpturePlanes.prepare(original,rig.labels[pose],scale,details);
        FloatArrayList result=new FloatArrayList();var patches=new ArrayList<AvianSculpturePalette.Patch>();
        for(int i=0;i<original.length;i+=32){
            String bone=rig.labels[pose][i/32];int face=occurrences.merge(bone,1,Integer::sum)-1;
            int restAt=rig.referenceFaces.get(bone).get(face);
            if(planes.skip()[i/32])continue;
            Vector3f p=new Vector3f((original[i]-cx)*scale,(original[i+1]-floor)*scale,(original[i+2]-cz)*scale);
            p.add(planes.offsets()[i/32]);
            Vector3f a=new Vector3f(original[i+8]-original[i],original[i+9]-original[i+1],original[i+10]-original[i+2]).mul(scale);
            Vector3f c=new Vector3f(original[i+24]-original[i],original[i+25]-original[i+1],original[i+26]-original[i+2]).mul(scale);
            float width=a.length(),height=c.length();if(width<.00001F||height<.00001F)continue;
            var region=AvianSculpturePalette.region(bone);
            float step=region==AvianSculpturePalette.Region.BODY||region==AvianSculpturePalette.Region.CREST?1:.5F;
            int across=(int)Math.ceil(width/step),up=(int)Math.ceil(height/step);
            float[] rest=rig.reference;int j=restAt;
            float rw=new Vector3f(rest[j+8]-rest[j],rest[j+9]-rest[j+1],rest[j+10]-rest[j+2]).length()/(float)rig.height;
            float rh=new Vector3f(rest[j+24]-rest[j],rest[j+25]-rest[j+1],rest[j+26]-rest[j+2]).length()/(float)rig.height;
            for(int u=0;u<across;u++)for(int v=0;v<up;v++){
                float startU=u*step,endU=Math.min(startU+step,width),startV=v*step,endV=Math.min(startV+step,height);
                float u0=startU/width,u1=endU/width,v0=startV/height,v1=endV/height;
                float tu=startU-(float)Math.floor(startU),tv=startV-(float)Math.floor(startV);
                vertex(result,p,a,c,u0,v0,tu,tv,original,i);vertex(result,p,a,c,u1,v0,tu+endU-startU,tv,original,i);
                vertex(result,p,a,c,u1,v1,tu+endU-startU,tv+endV-startV,original,i);vertex(result,p,a,c,u0,v1,tu,tv+endV-startV,original,i);
                float um=(u0+u1)*.5F,vm=(v0+v1)*.5F;
                float rx=rest[j]+(rest[j+8]-rest[j])*um+(rest[j+24]-rest[j])*vm;
                float ry=rest[j+1]+(rest[j+9]-rest[j+1])*um+(rest[j+25]-rest[j+1])*vm;
                float rz=rest[j+2]+(rest[j+10]-rest[j+2])*um+(rest[j+26]-rest[j+2])*vm;
                boolean eye=rig.gems.contains(bone),socket=rig.sockets.contains(bone);
                if(rig.paintedEyes.contains(bone)&&Math.abs(rest[j+5])>.7F){
                    float zmin=Math.min(rest[j+2],Math.min(rest[j+10],rest[j+26])),zmax=Math.max(rest[j+2],Math.max(rest[j+10],rest[j+26]));
                    float ymin=Math.min(rest[j+1],Math.min(rest[j+9],rest[j+25])),ymax=Math.max(rest[j+1],Math.max(rest[j+9],rest[j+25]));
                    float alongZ=(rz-zmin)/Math.max(.0001F,zmax-zmin),cY=(ry-ymin)/Math.max(.0001F,ymax-ymin);
                    double distance=Math.hypot((alongZ-.28F)/.12F,(cY-.65F)/.14F);eye=distance<1;socket=distance>=1&&distance<1.4;
                }
                patches.add(new AvianSculpturePalette.Patch(bone,um,vm,rw,rh,
                        (float)((rx-(rig.bounds[0]+rig.bounds[3])*.5)/rig.height),
                        (float)((ry-rig.bounds[1])/rig.height),
                        (float)((rz-(rig.bounds[2]+rig.bounds[5])*.5)/rig.height),rest[j+6],rest[j+7],socket,eye,rig.beaks.contains(bone)));
            }
        }
        float[] vertices=result.toFloatArray();return new Mesh(vertices,extent(vertices),original.length/32,patches.toArray(AvianSculpturePalette.Patch[]::new));
    }
    private static void vertex(FloatArrayList out,Vector3f p,Vector3f a,Vector3f b,float u,float v,float texU,float texV,float[] raw,int at){
        out.add(p.x+a.x*u+b.x*v);out.add(p.y+a.y*u+b.y*v);out.add(p.z+a.z*u+b.z*v);out.add(texU);out.add(texV);
        out.add(raw[at+5]);out.add(raw[at+6]);out.add(raw[at+7]);
    }
    public static float yaw(AvianSculptureBlockEntity sculpture){
        return AvianSculptureCollisions.yaw(sculpture);
    }
    public static net.minecraft.world.phys.AABB renderBounds(AvianSculptureBlockEntity sculpture){
        var b=liveMesh(sculpture).bounds();var transform=AvianSculptureCollisions.matrix(sculpture);var pos=sculpture.getBlockPos();net.minecraft.world.phys.AABB result=null;
        for(int corner=0;corner<8;corner++){var p=transform.transformPosition(new Vector3f((float)b[(corner&1)==0?0:3],(float)b[(corner&2)==0?1:4],(float)b[(corner&4)==0?2:5]));
            var point=new net.minecraft.world.phys.Vec3(pos.getX()+p.x,pos.getY()+p.y,pos.getZ()+p.z);var box=new net.minecraft.world.phys.AABB(point,point);result=result==null?box:result.minmax(box);}
        return result.inflate(.01);
    }
    public static void render(AvianSculptureBlockEntity sculpture,PoseStack matrices,MultiBufferSource buffers,int fallbackLight,int overlay){
        if(!sculpture.hasCurrentRenderBounds())sculpture.cacheRenderBounds(renderBounds(sculpture));
        if(!Minecraft.getInstance().levelRenderer.getFrustum().isVisible(sculpture.getRenderBoundingBox()))return;
        var data=sculpture.data();var original=liveMesh(sculpture);var matrix=AvianSculptureCollisions.matrix(sculpture);var surface=SURFACES.get(sculpture);
        if(surface==null||!surface.matches(sculpture,original,matrix)){surface=AvianSculptureSurface.bake(sculpture,original,matrix);SURFACES.put(sculpture,surface);}
        var mesh=surface.mesh;float[] vertices=mesh.vertices();float yaw=yaw(sculpture);
        var appearance=LOOKS.get(sculpture);
        if(appearance==null||appearance.mesh!=mesh||appearance.variation!=data.variation()||!appearance.preference.equals(data.material())){
            var colors=new AvianSculpturePalette.Swatch[mesh.patches().length];
            for(int i=0;i<colors.length;i++)colors[i]=AvianSculpturePalette.at(data,mesh.patches()[i]);
            appearance=new Appearance(mesh,data.material(),data.variation(),colors);LOOKS.put(sculpture,appearance);
        }
        int key=data.size()*128+Math.max(0,data.pose())*16+data.rotation();long tick=sculpture.getLevel()==null?0:sculpture.getLevel().getGameTime()/10;
        if(sculpture.cliffRelief())key=31*key+Objects.hash(sculpture.reliefPitch(),sculpture.reliefRoll(),sculpture.reliefDepth());
        var lights=LIGHTS.get(sculpture);
        if(lights==null||lights.mesh!=mesh||lights.tick!=tick||lights.key!=key||lights.yaw!=yaw){
            boolean ancientNight=sculpture.getLevel()!=null&&sculpture.getLevel().dimensionType().hasSkyLight()
                    &&net.minecraft.util.Mth.cos(sculpture.getLevel().getTimeOfDay(1)*net.minecraft.util.Mth.TWO_PI)<-.1F
                    &&(sculpture.ancient()||sculpture.getLevel().getBiome(sculpture.getBlockPos()).is(EdDYON.guaniao.world.AvianForestClimate.BIOME));
            int[] values=new int[vertices.length/32];
            for(int q=0;q<values.length;q++){
                int at=q*32;double x=0,y=0,z=0;for(int n=0;n<4;n++){x+=vertices[at+n*8];y+=vertices[at+n*8+1];z+=vertices[at+n*8+2];}
                x*=.25;y*=.25;z*=.25;
                var pos=sculpture.getBlockPos();values[q]=fallbackLight;
                if(sculpture.getLevel()!=null){var sample=BlockPos.containing(pos.getX()+x+vertices[at+5]*.02,pos.getY()+y+vertices[at+6]*.02,pos.getZ()+z+vertices[at+7]*.02);
                    if(sculpture.getLevel().getBlockState(sample).isSolidRender(sculpture.getLevel(),sample))sample=BlockPos.containing(pos.getX()+x,pos.getY()+y,pos.getZ()+z);
                    values[q]=LevelRenderer.getLightColor(sculpture.getLevel(),sample);
                }
                if(ancientNight&&appearance.values[q].kind==AvianSculpturePalette.Kind.GEM
                        &&(mesh.patches()[q].eyeGem()||AvianSculpturePalette.region(mesh.patches()[q].bone())==AvianSculpturePalette.Region.EYE)){
                    values[q]=net.minecraft.client.renderer.LightTexture.pack(Math.max(11,net.minecraft.client.renderer.LightTexture.block(values[q])),
                            net.minecraft.client.renderer.LightTexture.sky(values[q]));
                }
            }
            lights=new LightSamples(mesh,tick,key,yaw,values);LIGHTS.put(sculpture,lights);
        }
        var colors=appearance.values;var samples=lights.values;
        if(!AvianStaticMeshCache.draw(sculpture,mesh,colors,samples,fallbackLight,overlay,matrices,buffers,
                out->write(new PoseStack(),out,mesh,colors,samples,fallbackLight,overlay)))draw(matrices,buffers,mesh,colors,samples,fallbackLight,overlay);
    }
    public static void renderItem(AvianSculptureData data,PoseStack matrices,MultiBufferSource buffers,int light,int overlay){
        var small=new AvianSculptureData(data.material(),Math.max(0,data.pose()),12,0,data.variation(),data.species());
        var appearance=ITEMS.computeIfAbsent(small,value->{
            var mesh=mesh(value);var colors=new AvianSculpturePalette.Swatch[mesh.patches().length];
            for(int i=0;i<colors.length;i++)colors[i]=AvianSculpturePalette.at(value,mesh.patches()[i]);
            return new Appearance(mesh,value.material(),value.variation(),colors);
        });
        var b=appearance.mesh.bounds();float scale=(float)(.78/Math.max(b[4]-b[1],Math.hypot(b[3]-b[0],b[5]-b[2])));
        matrices.pushPose();matrices.translate(.5,.08,.5);matrices.mulPose(Axis.YP.rotationDegrees(210));
        matrices.scale(scale,scale,scale);draw(matrices,buffers,appearance.mesh,appearance.values,null,light,overlay);matrices.popPose();
    }
    private static final Map<Mesh,AvianSculpturePalette.Swatch[]> STONE_ONLY=new WeakHashMap<>();
    public static void renderStoneBird(AvianSculptureData data,PoseStack matrices,MultiBufferSource buffers,int light,int overlay){
        var mesh=mesh(data);var colors=STONE_ONLY.computeIfAbsent(mesh,value->{var result=new AvianSculpturePalette.Swatch[value.patches().length];Arrays.fill(result,AvianSculpturePalette.Swatch.STONE);return result;});
        draw(matrices,buffers,mesh,colors,null,light,overlay);
    }
    private static void draw(PoseStack matrices,MultiBufferSource buffers,Mesh mesh,AvianSculpturePalette.Swatch[] colors,int[] lights,int fallbackLight,int overlay){
        write(matrices,buffers.getBuffer(AvianSculptureRenderType.STONE),mesh,colors,lights,fallbackLight,overlay);
    }
    private static void write(PoseStack matrices,com.mojang.blaze3d.vertex.VertexConsumer buffer,Mesh mesh,AvianSculpturePalette.Swatch[] colors,int[] lights,int fallbackLight,int overlay){
        float[] vertices=mesh.vertices();
        var matrix=matrices.last().pose();var normal=new Vector3f();
        for(int i=0;i<vertices.length;i+=8){
            normal.set(vertices[i+5],vertices[i+6],vertices[i+7]);matrices.last().normal().transform(normal).normalize();
            var material=colors[i/32];var sprite=SPRITES.computeIfAbsent(material,
                    swatch->Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(swatch.texture));
            buffer.vertex(matrix,vertices[i],vertices[i+1],vertices[i+2]).color((material.tint>>16)&255,(material.tint>>8)&255,material.tint&255,255)
                    .uv(sprite.getU((.001F+vertices[i+3]*.998F)*16),sprite.getV((.001F+vertices[i+4]*.998F)*16)).overlayCoords(overlay)
                    .uv2(lights==null?fallbackLight:lights[i/32]).normal(normal.x,normal.y,normal.z).endVertex();
        }
    }
    private record MeshKey(String species,int size,int pose){}
    public record Mesh(float[] vertices,double[] bounds,int originalQuads,AvianSculpturePalette.Patch[] patches){}
    private record Appearance(Mesh mesh,String preference,long variation,AvianSculpturePalette.Swatch[] values){}
    private record LightSamples(Mesh mesh,long tick,int key,float yaw,int[] values){}
}
