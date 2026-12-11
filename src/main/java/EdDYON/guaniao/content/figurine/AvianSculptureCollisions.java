package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.GuaniaoMod;
import com.google.gson.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/** Shared, static collision geometry derived from the original frozen bird cubes. No collider entities or block filling. */
public final class AvianSculptureCollisions {
    private static final Map<Level,Index> WORLDS=new WeakHashMap<>();
    private static Map<String,List<List<float[]>>> profiles;
    private static List<List<float[]>> harmonyProfiles;
    private record Key(String species,int pose,int size,int rotation,int facing,float pitch,float roll,float yaw,float depth){}
    private static Key key(AvianSculptureBlockEntity b){var d=b.data();return new Key(d.species(),Math.max(0,d.pose()),d.size(),d.rotation(),b.getBlockState().getValue(AvianSculptureBlock.FACING).get2DDataValue(),b.reliefPitch(),b.reliefRoll(),b.reliefYaw(),b.reliefDepth());}
    private static Object key(BlockEntity b){return b instanceof AvianSculptureBlockEntity bird?key(bird):b instanceof BirdFigurineBlockEntity figurine?figurine.data():b.getBlockState();}
    private static final class Index {
        final Map<BlockPos,Entry> positions=new HashMap<>();
        final Map<Long,Set<Entry>> chunks=new HashMap<>();
    }
    private static final class Entry {
        final WeakReference<BlockEntity> bird;final Object key;final BlockPos pos;final List<Cube> cubes;final AABB bounds;final double step;List<AABB> boxes;LongSet navigation;
        Entry(BlockEntity b){bird=new WeakReference<>(b);key=key(b);pos=b.getBlockPos();cubes=cubes(b);step=b instanceof AvianSculptureBlockEntity sculpture?Math.max(.25,Math.min(.75,sculpture.data().size()/48.0)):.25;AABB total=null;for(var c:cubes)total=total==null?c.bounds:total.minmax(c.bounds);bounds=total==null?new AABB(pos):total;if(b instanceof BirdFigurineBlockEntity)boxes=List.of(bounds);}
        List<AABB> boxes(){if(boxes==null){var result=new ArrayList<AABB>();for(var c:cubes)c.columns(step,result);boxes=List.copyOf(result);}return boxes;}
        LongSet navigation(){
            if(navigation==null){navigation=new LongOpenHashSet();for(var b:boxes())
                for(int x=(int)Math.floor(b.minX+1e-7);x<=Math.floor(b.maxX-1e-7);x++)
                for(int y=(int)Math.floor(b.minY+1e-7);y<=Math.floor(b.maxY-1e-7);y++)
                for(int z=(int)Math.floor(b.minZ+1e-7);z<=Math.floor(b.maxZ-1e-7);z++)navigation.add(BlockPos.asLong(x,y,z));
            }return navigation;
        }
    }
    private record Cube(Vec3 origin,Vec3 u,Vec3 v,Vec3 w,AABB bounds){
        void columns(double step,List<AABB> output){
            var inverse=new Matrix3f((float)u.x,(float)u.y,(float)u.z,(float)v.x,(float)v.y,(float)v.z,(float)w.x,(float)w.y,(float)w.z).invert();
            Vec3[] rows={new Vec3(inverse.m00(),inverse.m10(),inverse.m20()),new Vec3(inverse.m01(),inverse.m11(),inverse.m21()),new Vec3(inverse.m02(),inverse.m12(),inverse.m22())};
            for(int x=(int)Math.floor(bounds.minX/step);x<Math.ceil(bounds.maxX/step);x++)for(int z=(int)Math.floor(bounds.minZ/step);z<Math.ceil(bounds.maxZ/step);z++){
                double x0=Math.max(bounds.minX,x*step),x1=Math.min(bounds.maxX,(x+1)*step),z0=Math.max(bounds.minZ,z*step),z1=Math.min(bounds.maxZ,(z+1)*step);
                double cx=(x0+x1)*.5,cz=(z0+z1)*.5,low=bounds.minY,high=bounds.maxY;boolean hit=true;
                for(var r:rows){double a=r.x*(cx-origin.x)+r.z*(cz-origin.z)-r.y*origin.y,margin=Math.abs(r.x)*(x1-x0)*.5+Math.abs(r.z)*(z1-z0)*.5;
                    if(Math.abs(r.y)<1e-10){if(a+margin<0||a-margin>1){hit=false;break;}}
                    else {double y0=(-margin-a)/r.y,y1=(1+margin-a)/r.y;low=Math.max(low,Math.min(y0,y1));high=Math.min(high,Math.max(y0,y1));if(low>=high){hit=false;break;}}
                }
                if(hit&&x1>x0&&z1>z0&&high-low>1e-6)output.add(new AABB(x0,low,z0,x1,high,z1));
            }
        }
    }
    private AvianSculptureCollisions(){}
    public static float yaw(AvianSculptureBlockEntity b){return 180-b.getBlockState().getValue(AvianSculptureBlock.FACING).toYRot()-b.data().rotation()*22.5F+b.reliefYaw();}
    /** The same affine transform is used by visible geometry, terrain clipping and both physics sides. */
    public static Matrix4f matrix(AvianSculptureBlockEntity b){
        var m=new Matrix4f().translation(.5F,0,.5F).rotateY((float)Math.toRadians(yaw(b)));
        if(b.cliffRelief())m.rotateX((float)Math.toRadians(b.reliefPitch())).rotateZ((float)Math.toRadians(b.reliefRoll())).scale(1,1,b.reliefDepth());
        return m;
    }
    private static Map<String,List<List<float[]>>> profiles(){
        if(profiles!=null)return profiles;
        try(var input=GuaniaoMod.class.getResourceAsStream("/data/guaniao/sculpture/collision_profiles.json")){
            if(input==null)throw new IllegalStateException("Missing authored sculpture collision profiles");
            var json=JsonParser.parseReader(new InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonObject();var result=new HashMap<String,List<List<float[]>>>();
            for(String species:AvianSculptureData.SPECIES){var poses=new ArrayList<List<float[]>>();for(var pose:json.getAsJsonArray(species)){
                var cubes=new ArrayList<float[]>();for(var cube:pose.getAsJsonArray()){var a=cube.getAsJsonArray();if(a.size()!=12)throw new IllegalStateException("Invalid sculpture cube: "+species);float[] values=new float[12];for(int n=0;n<12;n++){values[n]=a.get(n).getAsFloat();if(!Float.isFinite(values[n]))throw new IllegalStateException("Nonfinite sculpture cube: "+species);}cubes.add(values);}poses.add(List.copyOf(cubes));
            }if(poses.size()!=AvianSculptureData.poseCount(species))throw new IllegalStateException("Collision pose count differs: "+species);result.put(species,List.copyOf(poses));}
            return profiles=Map.copyOf(result);
        }catch(IOException e){throw new IllegalStateException("Cannot read sculpture collisions",e);}
    }
    private static List<List<float[]>> harmonyProfiles(){
        if(harmonyProfiles!=null)return harmonyProfiles;
        try(var input=GuaniaoMod.class.getResourceAsStream("/data/guaniao/sculpture/harmony_collision_profiles.json")){
            if(input==null)throw new IllegalStateException("Missing harmony collision profiles");
            var json=JsonParser.parseReader(new InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonArray();var poses=new ArrayList<List<float[]>>();
            for(var pose:json){var parts=new ArrayList<float[]>();for(var cube:pose.getAsJsonArray()){
                var values=cube.getAsJsonArray();if(values.size()!=12)throw new IllegalStateException("Invalid harmony collision cube");
                var part=new float[12];for(int i=0;i<12;i++){part[i]=values.get(i).getAsFloat();if(!Float.isFinite(part[i]))throw new IllegalStateException("Nonfinite harmony collision cube");}parts.add(part);
            }poses.add(List.copyOf(parts));}
            if(poses.size()!=4)throw new IllegalStateException("Invalid harmony pose count");return harmonyProfiles=List.copyOf(poses);
        }catch(IOException error){throw new IllegalStateException("Cannot read harmony collision profiles",error);}
    }
    private static List<Cube> cubes(BlockEntity block){
        if(block instanceof BirdFigurineBlockEntity figurine){
            var b=BirdFigurineBlock.bodyBounds(figurine.data()).move(block.getBlockPos());
            return List.of(new Cube(new Vec3(b.minX,b.minY,b.minZ),new Vec3(b.getXsize(),0,0),new Vec3(0,b.getYsize(),0),new Vec3(0,0,b.getZsize()),b));
        }
        var result=new ArrayList<Cube>();Matrix4f m;List<float[]> parts;
        if(block instanceof AvianSculptureBlockEntity b){m=matrix(b).scale(b.data().size());parts=profiles().get(b.data().species()).get(Math.max(0,b.data().pose()));}
        else{var state=block.getBlockState();m=new Matrix4f().translation(.5F,0,.5F).rotateY((float)Math.toRadians(180-state.getValue(AvianHarmonyBlock.FACING).toYRot())).scale(AvianHarmonyBlock.MONUMENT_SCALE*AvianHarmonyBlock.MODEL_SCALE);parts=harmonyProfiles().get(state.getValue(AvianHarmonyBlock.POSE));}
        var offset=Vec3.atLowerCornerOf(block.getBlockPos());
        for(var a:parts){
            var p=m.transformPosition(new Vector3f(a[0],a[1],a[2]));var du=m.transformDirection(new Vector3f(a[3],a[4],a[5]));var dv=m.transformDirection(new Vector3f(a[6],a[7],a[8]));var dw=m.transformDirection(new Vector3f(a[9],a[10],a[11]));
            var origin=new Vec3(p.x,p.y,p.z).add(offset);var u=new Vec3(du.x,du.y,du.z);var v=new Vec3(dv.x,dv.y,dv.z);var w=new Vec3(dw.x,dw.y,dw.z);AABB bounds=null;
            for(int n=0;n<8;n++){var corner=origin.add(u.scale(n&1)).add(v.scale((n>>1)&1)).add(w.scale((n>>2)&1));var point=new AABB(corner,corner);bounds=bounds==null?point:bounds.minmax(point);}
            result.add(new Cube(origin,u,v,w,bounds.inflate(.00001)));
        }return List.copyOf(result);
    }
    private static void cells(AABB box,java.util.function.LongConsumer consumer){for(int x=(int)Math.floor(box.minX/16);x<=Math.floor(box.maxX/16);x++)for(int z=(int)Math.floor(box.minZ/16);z<=Math.floor(box.maxZ/16);z++)consumer.accept(ChunkPos.asLong(x,z));}
    private static void remove(Index index,Entry entry){index.positions.remove(entry.pos,entry);cells(entry.bounds,k->{var set=index.chunks.get(k);if(set!=null){set.remove(entry);if(set.isEmpty())index.chunks.remove(k);}});}
    public static synchronized void update(BlockEntity bird){
        var level=bird.getLevel();if(level==null||bird.isRemoved())return;
        if(bird instanceof BirdFigurineBlockEntity figurine){
            var bounds=BirdFigurineBlock.bodyBounds(figurine.data());
            if(bounds.minX>=0&&bounds.maxX<=1&&bounds.minZ>=0&&bounds.maxZ<=1&&bounds.maxY<=1){remove(bird);return;}
        }
        var index=WORLDS.computeIfAbsent(level,l->new Index());var old=index.positions.get(bird.getBlockPos());
        if(old!=null&&old.bird.get()==bird&&old.key.equals(key(bird)))return;if(old!=null)remove(index,old);var entry=new Entry(bird);index.positions.put(entry.pos,entry);cells(entry.bounds,k->index.chunks.computeIfAbsent(k,v->new HashSet<>()).add(entry));
    }
    public static synchronized void remove(BlockEntity bird){var index=WORLDS.get(bird.getLevel());if(index!=null){var entry=index.positions.get(bird.getBlockPos());if(entry!=null&&entry.bird.get()==bird)remove(index,entry);}}
    public static synchronized List<VoxelShape> query(Level level,AABB box){
        var index=WORLDS.get(level);if(index==null)return List.of();var candidates=new HashSet<Entry>();cells(box,k->{var entries=index.chunks.get(k);if(entries!=null)candidates.addAll(entries);});if(candidates.isEmpty())return List.of();
        var result=new ArrayList<VoxelShape>();for(var entry:candidates){var bird=entry.bird.get();if(bird==null||bird.isRemoved()||!level.hasChunkAt(entry.pos)){remove(index,entry);continue;}if(!entry.bounds.intersects(box))continue;
            if(!entry.key.equals(key(bird))){update(bird);return query(level,box);}
            for(var collision:entry.boxes())if(collision.intersects(box))result.add(Shapes.create(collision));
        }return result;
    }
    /** Vanilla block rays only visit the voxel under the ray, not a tall figurine's anchor below it. */
    public static synchronized BlockHitResult pickFigurine(Level level,Vec3 from,Vec3 to,BlockHitResult current){
        var index=WORLDS.get(level);if(index==null)return current;
        var candidates=new HashSet<Entry>();cells(new AABB(from,to).inflate(.00001),k->{var entries=index.chunks.get(k);if(entries!=null)candidates.addAll(entries);});
        double nearest=from.distanceToSqr(current.getLocation());BlockHitResult result=current;
        for(var entry:candidates){
            var block=entry.bird.get();if(!(block instanceof BirdFigurineBlockEntity)||block.isRemoved()||!level.hasChunkAt(entry.pos))continue;
            var hit=Shapes.create(entry.bounds).clip(from,to,BlockPos.ZERO);
            if(hit!=null&&from.distanceToSqr(hit.getLocation())<nearest){nearest=from.distanceToSqr(hit.getLocation());result=new BlockHitResult(hit.getLocation(),hit.getDirection(),entry.pos,hit.isInside());}
        }return result;
    }
    /** A cached voxel footprint keeps native node evaluation independent of statue cube count. */
    public static synchronized boolean blocksNavigation(Level level,BlockPos pos){
        var index=WORLDS.get(level);if(index==null)return false;var entries=index.chunks.get(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4));if(entries==null)return false;
        for(var entry:entries){
            if(pos.getX()+1<=entry.bounds.minX||pos.getX()>=entry.bounds.maxX||pos.getY()+1<=entry.bounds.minY||pos.getY()>=entry.bounds.maxY||pos.getZ()+1<=entry.bounds.minZ||pos.getZ()>=entry.bounds.maxZ)continue;
            var bird=entry.bird.get();if(bird==null||bird.isRemoved()||!level.hasChunkAt(entry.pos)){remove(index,entry);return blocksNavigation(level,pos);}
            if(entry.navigation().contains(pos.asLong()))return true;
        }return false;
    }
    public static VoxelShape anchorShape(BlockEntity bird){
        if(bird.getLevel()==null)return Shapes.empty();update(bird);var bounds=new AABB(bird.getBlockPos());VoxelShape shape=Shapes.empty();
        for(var part:query(bird.getLevel(),bounds))shape=Shapes.or(shape,Shapes.create(part.bounds().intersect(bounds)).move(-bounds.minX,-bounds.minY,-bounds.minZ));return shape;
    }
}
