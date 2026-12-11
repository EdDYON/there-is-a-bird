package EdDYON.guaniao.world;

import EdDYON.guaniao.content.figurine.*;
import EdDYON.guaniao.registry.GuaniaoBlocks;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/** Chunk-clipped sweeps: curved roots, inclined timber brackets and wall-attached original bird meshes. */
public final class AvianCliffDecorations {
    private record Tube(Vec3 a,Vec3 b,double ra,double rb){}
    private record Crown(Vec3 center,double radius,double height){}
    private record Tree(List<Tube> wood,List<Crown> leaves){}
    private static final Map<AvianBasinTerrain.Context,Map<AvianBasinShape.Basin,List<Tree>>> ROOTS=Collections.synchronizedMap(new WeakHashMap<>());
    private AvianCliffDecorations(){}
    private static boolean natural(BlockState s){return s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(BlockTags.DIRT)||s.is(Blocks.CALCITE)||s.is(Blocks.MOSSY_COBBLESTONE);}
    private static boolean writable(WorldGenLevel level,BlockPos p){var s=level.getBlockState(p);return level.ensureCanWrite(p)&&!s.hasBlockEntity()&&(natural(s)||s.isAir()||s.canBeReplaced());}
    private static boolean owned(BlockPos p,ChunkPos chunk){return p.getX()>>4==chunk.x&&p.getZ()>>4==chunk.z;}
    public static void decorate(WorldGenLevel level,ChunkPos chunk,AvianBasinShape.Basin basin){
        var context=AvianBasinTerrain.context(level.getLevel().getChunkSource().randomState());
        if(context==null)return;
        int x0=chunk.getMinBlockX(),z0=chunk.getMinBlockZ();
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            var c=AvianBasinTerrain.column(level.getLevel(),x,z);if(c.shape()==null||c.shape().radius()<.82||c.shape().radius()>1.10)continue;
            int top=Math.min(level.getMaxBuildHeight()-2,level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,x,z));
            for(int y=19;y<=top;y++){
                var p=new BlockPos(x,y,z);var state=level.getBlockState(p);if(!natural(state))continue;
                Direction air=null;for(var d:Direction.values())if(level.getBlockState(p.relative(d)).isAir()){air=d;break;}
                if(air==null)continue;
                double bed=AvianBasinCliffs.bed(basin,x,y,z),vein=Math.abs(Math.sin(bed/19.0));int band=Math.floorMod((int)Math.floor(bed/9),9);
                double patch=Math.sin(x/19.0+Math.cos(z/37.0)*1.9)+.6*Math.cos(z/23.0-x/43.0);
                boolean wet=y<96&&Math.sin(x/37.0+z/53.0+basin.phase())+.55*Math.cos(z/29.0-x/61.0)+.4*Math.cos(y/13.0)>.3;
                boolean ledge=air==Direction.UP&&level.getBlockState(p.east()).isSolid()&&level.getBlockState(p.west()).isSolid()
                        &&level.getBlockState(p.north()).isSolid()&&level.getBlockState(p.south()).isSolid();
                if(ledge&&state.is(BlockTags.DIRT))continue;
                if(ledge&&patch>.15){
                    level.setBlock(p,(wet?Blocks.MOSS_BLOCK:Blocks.GRASS_BLOCK).defaultBlockState(),2);
                    int pick=Math.floorMod(x*37+z*59+y*11,67);var plant=(pick==0?Blocks.FLOWERING_AZALEA:pick<5?Blocks.AZURE_BLUET:pick<16?Blocks.FERN:pick<27?Blocks.GRASS:Blocks.MOSS_CARPET).defaultBlockState();
                    if(pick<32&&plant.canSurvive(level,p.above()))level.setBlock(p.above(),plant,2);
                    continue;
                }
                var material=wet&&patch>.05?Blocks.MOSSY_COBBLESTONE:vein<.05&&Math.sin(x/41.0+z/57.0+basin.phase())>.25?Blocks.CALCITE:band<2?Blocks.TUFF:band<5?Blocks.ANDESITE:Blocks.STONE;
                level.setBlock(p,material.defaultBlockState(),2);
                if(air.getAxis().isHorizontal()&&Math.floorMod(x*37+z*19,113)==0&&y>46&&y<top-2){
                    var at=p.relative(air);if(owned(at,chunk))vine(level,at,air.getOpposite(),8+Math.floorMod(x+z,13),chunk);
                }
                if(air==Direction.DOWN&&Math.floorMod(x*17+z*31+y,61)==0){
                    var at=p.below();var spore=Blocks.SPORE_BLOSSOM.defaultBlockState();if(Math.floorMod(x+z,3)==0&&spore.canSurvive(level,at))level.setBlock(at,spore,2);
                    else berries(level,at,5+Math.floorMod(x-z,7));
                }
            }
        }
        for(var tree:roots(context,basin)){
            for(var tube:tree.wood)sweep(level,chunk,tube);
            for(var crown:tree.leaves)leaves(level,chunk,crown);
        }
        for(var site:context.cliffs(basin)){
            if(Math.abs(site.front().x-(x0+8))>72||Math.abs(site.front().z-(z0+8))>72)continue;
            deck(level,chunk,site);
            if(site.id()==0||site.id()==2)carving(level,chunk,site);
            if(site.id()==1)spring(level,chunk,site);
        }
    }
    private static void vine(WorldGenLevel level,BlockPos start,Direction back,int length,ChunkPos chunk){
        var state=Blocks.VINE.defaultBlockState().setValue(VineBlock.PROPERTY_BY_DIRECTION.get(back),true);
        for(int h=0;h<length;h++){var p=start.below(h);if(!owned(p,chunk)||!level.ensureCanWrite(p)||!level.getBlockState(p).isAir()||!state.canSurvive(level,p))break;level.setBlock(p,state,2);}
    }
    private static void berries(WorldGenLevel level,BlockPos start,int length){
        for(int h=0;h<length;h++){var p=start.below(h);var state=(h==length-1?Blocks.CAVE_VINES:Blocks.CAVE_VINES_PLANT).defaultBlockState().setValue(CaveVines.BERRIES,h%3==1);
            if(!level.ensureCanWrite(p)||!level.getBlockState(p).isAir()||!state.canSurvive(level,p))break;level.setBlock(p,state,2);}
    }
    private static boolean eligible(AvianBasinTerrain.Context context,Vec3 point){
        var c=context.column(Mth.floor(point.x),Mth.floor(point.z));
        return c.weight()>=.999999&&c.shape()!=null&&c.shape().radius()>.80&&c.shape().radius()<1.12&&c.height()>30;
    }
    private static List<Tree> roots(AvianBasinTerrain.Context context,AvianBasinShape.Basin basin){
        Map<AvianBasinShape.Basin,List<Tree>> cache;
        synchronized(ROOTS){cache=ROOTS.computeIfAbsent(context,ignored->Collections.synchronizedMap(new LinkedHashMap<>(32,.75F,true){
            @Override protected boolean removeEldestEntry(Map.Entry<AvianBasinShape.Basin,List<Tree>> entry){return size()>64;}
        }));}
        return cache.computeIfAbsent(basin,b->{
        var result=new ArrayList<Tree>();
        for(int id=0;id<12;id++){
            double angle=b.phase()+id*Math.PI/6+.04*Math.sin(id+b.phase());double x=b.x()+Math.cos(angle)*b.rx()*1.015,z=b.z()+Math.sin(angle)*b.rz()*1.015;
            int top=(int)Math.ceil(AvianBasinCliffs.interpolatedHeight(b,Mth.floor(x),Mth.floor(z)))+15;
            while(top>30){var shape=AvianBasinShape.sample(b,Mth.floor(x),Mth.floor(z));if(AvianBasinCliffs.interpolatedHeight(b,Mth.floor(x),Mth.floor(z))-top+AvianBasinCliffs.offset(shape,Mth.floor(x),top,Mth.floor(z))>0)break;top--;}
            if(top<65)continue;
            var base=new Vec3(x,top+.4,z);var outer=new Vec3(Math.cos(angle),0,Math.sin(angle));var tangent=new Vec3(-outer.z,0,outer.x);var wood=new ArrayList<Tube>();
            for(int branch=-1;branch<=1;branch++){
                Vec3 previous=base;
                for(int n=1;n<=24;n++){
                    double t=n/24.0,y=top-t*Math.min(branch==0?58:43+branch*6,top-31);
                    double drift=branch*15*t+Math.sin(t*Math.PI)*(4*Math.sin(id+branch*1.9)+4*Math.sin(t*3+id));
                    var p=AvianBasinCliffs.surface(b,angle,y,drift).add(outer.scale(-.4));
                    double start=(branch==0?2.8:1.8),end=branch==0?.8:.6;
                    wood.add(new Tube(previous,p,Mth.lerp(Math.pow((n-1)/24.0,.7),start,end),Mth.lerp(Math.pow(t,.7),start,end)));previous=p;
                }
            }
            var end=base.add(tangent.scale(5.5)).add(outer.scale(-2)).add(0,23,0);var control=base.add(tangent.scale(-3)).add(0,17,0);Vec3 previous=base;
            for(int n=1;n<=16;n++){double t=n/16.0;var p=base.scale((1-t)*(1-t)).add(control.scale(2*t*(1-t))).add(end.scale(t*t));wood.add(new Tube(previous,p,1.5-(n-1)/16.0,.0+1.5-t));previous=p;}
            var crowns=new ArrayList<Crown>();crowns.add(new Crown(end.add(0,2,0),7,4.5));
            for(int sign:new int[]{-1,1}){var tip=base.add(tangent.scale(sign*6)).add(outer.scale(1.5)).add(0,18+sign,0);wood.add(new Tube(base.add(0,14,0),tip,.8,.35));crowns.add(new Crown(tip.add(0,2.5,0),5.5,3.7));}
            boolean fits=wood.stream().allMatch(t->eligible(context,t.a)&&eligible(context,t.b))
                    &&crowns.stream().allMatch(c->eligible(context,c.center.add(c.radius,0,0))&&eligible(context,c.center.add(-c.radius,0,0))
                    &&eligible(context,c.center.add(0,0,c.radius))&&eligible(context,c.center.add(0,0,-c.radius)));
            if(fits)result.add(new Tree(List.copyOf(wood),List.copyOf(crowns)));
        }
        return List.copyOf(result);
    });}
    private static void sweep(WorldGenLevel level,ChunkPos chunk,Tube tube){
        var a=tube.a;var b=tube.b;double r=Math.max(tube.ra,tube.rb),dx=b.x-a.x,dy=b.y-a.y,dz=b.z-a.z,length=dx*dx+dy*dy+dz*dz;
        if(length<.0001)return;
        int minX=Math.max(chunk.getMinBlockX(),Mth.floor(Math.min(a.x,b.x)-r)),maxX=Math.min(chunk.getMaxBlockX(),Mth.floor(Math.max(a.x,b.x)+r));
        int minZ=Math.max(chunk.getMinBlockZ(),Mth.floor(Math.min(a.z,b.z)-r)),maxZ=Math.min(chunk.getMaxBlockZ(),Mth.floor(Math.max(a.z,b.z)+r));
        if(minX>maxX||minZ>maxZ)return;
        var axis=Math.abs(dy)>Math.max(Math.abs(dx),Math.abs(dz))?Direction.Axis.Y:Math.abs(dx)>Math.abs(dz)?Direction.Axis.X:Direction.Axis.Z;
        var log=Blocks.DARK_OAK_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS,axis);
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)for(int y=Math.max(19,Mth.floor(Math.min(a.y,b.y)-r));y<=Math.min(level.getMaxBuildHeight()-1,Mth.floor(Math.max(a.y,b.y)+r));y++){
            double t=Mth.clamp(((x+.5-a.x)*dx+(y+.5-a.y)*dy+(z+.5-a.z)*dz)/length,0,1),radius=Mth.lerp(t,tube.ra,tube.rb);
            double px=x+.5-a.x-dx*t,py=y+.5-a.y-dy*t,pz=z+.5-a.z-dz*t;if(px*px+py*py+pz*pz>radius*radius)continue;
            var p=new BlockPos(x,y,z);if(writable(level,p))level.setBlock(p,log,2);
        }
    }
    private static void leaves(WorldGenLevel level,ChunkPos chunk,Crown crown){
        var c=crown.center;double r=crown.radius;var leaf=Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        for(int x=Math.max(chunk.getMinBlockX(),Mth.floor(c.x-r));x<=Math.min(chunk.getMaxBlockX(),Mth.floor(c.x+r));x++)for(int z=Math.max(chunk.getMinBlockZ(),Mth.floor(c.z-r));z<=Math.min(chunk.getMaxBlockZ(),Mth.floor(c.z+r));z++)
            for(int y=Mth.floor(c.y-crown.height);y<=Math.min(level.getMaxBuildHeight()-1,Mth.floor(c.y+crown.height));y++){
                double q=((x-c.x)*(x-c.x)+(z-c.z)*(z-c.z))/(r*r)+(y-c.y)*(y-c.y)/(crown.height*crown.height);
                var p=new BlockPos(x,y,z);if(q<1+.08*Math.sin(x*1.3+y*.7+z*.9)&&level.ensureCanWrite(p)&&(level.getBlockState(p).isAir()||level.getBlockState(p).canBeReplaced()))level.setBlock(p,leaf,2);
            }
    }
    private static void deck(WorldGenLevel level,ChunkPos chunk,AvianBasinCliffs.Site site){
        for(int u=-22;u<=23;u++){
            int y=Mth.floor(site.height()-(site.id()==3?1:7)+u*.14);var face=AvianBasinCliffs.surface(site,y,u,false);var out=site.outer();
            for(int width=0;width<4;width++){
                var p=BlockPos.containing(face.subtract(out.scale(1+width)).add(0,-.05,0));if(!owned(p,chunk)||!writable(level,p))continue;
                var plank=Blocks.SPRUCE_PLANKS.defaultBlockState();if(Math.floorMod(u,7)==0&&width<3)plank=Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.getNearest(site.tangent().x,0,site.tangent().z));
                level.setBlock(p,plank,2);
                if(width==3&&Math.floorMod(u,3)!=0&&level.getBlockState(p.above()).isAir())level.setBlock(p.above(),Blocks.SPRUCE_FENCE.defaultBlockState(),2);
            }
            if(Math.floorMod(u,8)==0){var back=AvianBasinCliffs.surface(site,y-6,u,true);sweep(level,chunk,new Tube(face.subtract(out.scale(3)).add(0,-1,0),back.add(out.scale(1.5)),.55,.55));}
        }
    }
    public static BlockPos carvingAnchor(AvianBasinCliffs.Site site){
        double y=site.height()-9;var face=AvianBasinCliffs.surface(site,y,27,false);return BlockPos.containing(face.subtract(site.outer().scale(1.2)));
    }
    private static AvianSculptureData carvingData(AvianBasinCliffs.Site site){
        var basin=site.basin();var random=RandomSource.create((long)basin.x()*341873128712L+(long)basin.z()*132897987541L+Double.doubleToLongBits(basin.phase()));
        String standing=AvianSculptureData.SPECIES.get(random.nextInt(AvianSculptureData.SPECIES.size()));
        var flyers=AvianSculptureData.FLYING_SPECIES.stream().filter(species->!species.equals(standing)).toList();
        boolean flying=site.id()==2;String species=flying?flyers.get(random.nextInt(flyers.size())):standing;
        int pose=flying?AvianSculptureData.GROUND_POSES+random.nextInt(AvianSculptureData.POSES-AvianSculptureData.GROUND_POSES):random.nextInt(AvianSculptureData.GROUND_POSES);
        // Vary the existing two distant compositions; extra bird species never add extra relief sites.
        return new AvianSculptureData("stone",pose,flying?26:24,0,random.nextLong(),species);
    }
    private static void carving(WorldGenLevel level,ChunkPos chunk,AvianBasinCliffs.Site site){
        var initial=carvingAnchor(site);if(initial.getX()<chunk.getMinBlockX()-9||initial.getX()>chunk.getMaxBlockX()+9||initial.getZ()<chunk.getMinBlockZ()-9||initial.getZ()>chunk.getMaxBlockZ()+9)return;
        var left=AvianBasinCliffs.surface(site,site.height()-9,19,false);var right=AvianBasinCliffs.surface(site,site.height()-9,35,false);var tangent=right.subtract(left).normalize();
        var inward=new Vec3(-tangent.z,0,tangent.x).normalize();if(inward.dot(site.outer())>0)inward=inward.scale(-1);
        var facing=Direction.getNearest(inward.x,0,inward.z);BlockPos anchor=null;
        // Select from the shared density field before checking chunk ownership: neighboring feature jobs must agree on one anchor.
        for(int step=-8;step<=8;step++){var p=initial.relative(facing,step);if(!AvianBasinCliffs.rockAt(site,p)&&AvianBasinCliffs.rockAt(site,p.relative(facing.getOpposite()))){anchor=p;break;}}
        if(anchor==null||!owned(anchor,chunk)||!level.getBlockState(anchor).isAir())return;
        var back=anchor.relative(facing.getOpposite());if(!level.getBlockState(back).isFaceSturdy(level,back,facing))return;
        var state=GuaniaoBlocks.BIRD_SCULPTURE.get().defaultBlockState().setValue(AvianSculptureBlock.FACING,facing);
        level.setBlock(anchor,state,2);
        if(level.getBlockEntity(anchor) instanceof AvianSculptureBlockEntity bird){
            var tag=carvingData(site).write();
            var upper=AvianBasinCliffs.surface(site,site.height()+1,27,false);var lower=AvianBasinCliffs.surface(site,site.height()-9,27,false);
            float pitch=Mth.clamp((float)Math.toDegrees(Math.atan2(upper.subtract(lower).dot(site.outer()),10)),18,55);
            tag.putBoolean("Ancient",true);tag.putBoolean("CliffRelief",true);tag.putFloat("ReliefPitch",pitch);tag.putFloat("ReliefRoll",site.id()==0?-14:19);
            double yaw=Math.toDegrees(Math.atan2(-inward.x,-inward.z)),base=180-facing.toYRot();tag.putFloat("ReliefYaw",Mth.wrapDegrees((float)(yaw-base)));tag.putFloat("ReliefDepth",.48F);
            bird.load(tag);bird.setChanged();
        }
    }
    private static void spring(WorldGenLevel level,ChunkPos chunk,AvianBasinCliffs.Site site){
        var face=AvianBasinCliffs.surface(site,site.height()+3,-4,true);var p=BlockPos.containing(face.add(site.outer().scale(.8)));if(!owned(p,chunk))return;
        if(natural(level.getBlockState(p))&&level.ensureCanWrite(p)){level.setBlock(p,Blocks.WATER.defaultBlockState(),2);level.scheduleTick(p,Fluids.WATER,5);}
    }
}
