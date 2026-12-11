package EdDYON.guaniao.world;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Broad crowns, buttress roots and hollow trunks; bounded to the normal feature neighbor region. */
public final class AvianGiantTreeFeature extends Feature<NoneFeatureConfiguration> {
    public AvianGiantTreeFeature(Codec<NoneFeatureConfiguration> codec) { super(codec); }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level=context.level();BlockPos origin=context.origin();RandomSource random=context.random();
        var basin=AvianBasinTerrain.column(level.getLevel(),origin.getX(),origin.getZ());
        if(basin.shape()!=null&&basin.shape().clearing())return false;
        if(basin.shape()!=null){
            var b=basin.shape().basin();var lake=AvianBasinShape.mainLake(b);var pond=AvianBasinShape.secondLake(b);
            if(Math.hypot((origin.getX()-lake.x())/(lake.rx()+100),(origin.getZ()-lake.z())/(lake.rz()+100))<1
                    ||Math.hypot((origin.getX()-pond.x())/(pond.rx()+80),(origin.getZ()-pond.z())/(pond.rz()+80))<1)return false;
        }
        if(basin.shape()!=null&&basin.shape().radius()>.84&&basin.shape().radius()<1.04)return false;
        if(basin.shape()!=null&&(random.nextInt(7)!=0||AvianBasinShape.grove(basin.shape().basin(),origin.getX(),origin.getZ())<.27))return false;
        if (insideRuin(level,origin)) return false;
        if (!level.getBlockState(origin.below()).is(BlockTags.DIRT) || !level.getFluidState(origin).isEmpty()) return false;
        int height=42+random.nextInt(35), width=4+random.nextInt(3);
        if(origin.getY()+height+9>=level.getMaxBuildHeight())return false;
        // Do not push a trunk through a ruin, bridge, another trunk, or a steep hillside.
        for(int x=-1;x<=width+1;x++)for(int z=-1;z<=width+1;z++)for(int y=1;y<=height;y++)
            if(!replaceable(level,origin.offset(x,y,z)))return false;
        BlockState log=Blocks.DARK_OAK_LOG.defaultBlockState();
        int lean=random.nextBoolean()?1:-1;
        for(int y=0;y<height;y++){
            int taper=y>height*.82?2:y>height*.45?1:0, bendX=y>height*.55?lean:0, bendZ=y>height*.8?1:0;
            for(int x=0;x<width-taper;x++)for(int z=0;z<width-taper;z++){
                boolean hollow=x>=2&&x<width-2&&z>=2&&z<width-2&&y>1&&y<15;
                boolean opening=x>=2&&x<width-2&&z<2&&y>1&&y<5;
                if(!hollow&&!opening)put(level,origin.offset(x+bendX,y,z+bendZ),log);
            }
        }
        for(int x=0;x<width;x++)for(int z=0;z<width;z++)if(level.getBlockState(origin.offset(x,0,z)).is(Blocks.DARK_OAK_LOG))root(level,origin.offset(x,0,z),log);
        for(int direction=0;direction<4;direction++){
            int dx=direction==0?1:direction==1?-1:0,dz=direction==2?1:direction==3?-1:0;
            for(int step=0;step<8;step++)for(int y=0;y<=Math.max(0,4-step/2);y++)
                root(level,origin.offset(width/2+dx*(step+1),y,width/2+dz*(step+1)),log);
            int branchY=height-18+random.nextInt(11),length=4+random.nextInt(4);
            for(int step=0;step<=length;step++)for(int thick=0;thick<2;thick++)
                put(level,origin.offset(width/2+dx*step,branchY+step/2+thick,width/2+dz*step),log);
            crown(level,origin.offset(width/2+dx*length,branchY+length/2+3,width/2+dz*length),5+random.nextInt(2),4+random.nextInt(3),random);
        }
        crown(level,origin.offset(width/2,height,width/2),8+random.nextInt(2),5+random.nextInt(3),random);
        decorateFloor(level,origin,random);
        // Small genuine light sources keep new wild trunks safe as well as visually readable.
        for(int y=7;y<height;y+=8)for(int side=0;side<4;side++){
            int x=side<2?(side==0?-1:width):width/2,z=side<2?width/2:(side==2?-1:width);
            var at=origin.offset(x,y,z);
            if(level.ensureCanWrite(at)&&level.getBlockState(at).isAir())level.setBlock(at,Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,13),2);
        }
        return true;
    }
    private static void decorateFloor(WorldGenLevel level,BlockPos origin,RandomSource random){
        for(int n=0;n<32;n++){
            int x=random.nextInt(26)-11,z=random.nextInt(26)-11;
            for(int y=8;y>=-10;y--){
                var floor=origin.offset(x,y,z);if(!level.ensureCanWrite(floor)||!level.getBlockState(floor).is(BlockTags.DIRT))continue;
                var p=floor.above();if(!level.ensureCanWrite(p)||!level.getBlockState(p).isAir())break;
                BlockState plant=(n%9==0?Blocks.BROWN_MUSHROOM:n%4==0?Blocks.MOSS_CARPET:n%3==0?Blocks.GRASS:Blocks.FERN).defaultBlockState();
                if(plant.canSurvive(level,p))level.setBlock(p,plant,2);break;
            }
        }
    }
    private static void root(WorldGenLevel level,BlockPos pos,BlockState log){
        put(level,pos,log);
        if(!level.getBlockState(pos).is(Blocks.DARK_OAK_LOG))return;
        for(int n=1;n<=16&&pos.getY()-n>=level.getMinBuildHeight();n++){
            BlockPos below=pos.below(n);
            if(!replaceable(level,below))break;
            put(level,below,log);
        }
    }
    static boolean insideRuin(WorldGenLevel level,BlockPos pos) {
        return insideRuin(level,pos,16);
    }
    static boolean insideRuin(WorldGenLevel level,BlockPos pos,int clearance) {
        var registry=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        // Branches and crowns reach sixteen blocks beyond the trunk origin.
        // A trunk outside a ruin can still grow through its suspended sculptures.
        var chunk=new net.minecraft.world.level.ChunkPos(pos);var checked=new java.util.HashSet<String>();
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
            var nearby=new net.minecraft.world.level.ChunkPos(chunk.x+dx,chunk.z+dz);
            if(!level.hasChunk(nearby.x,nearby.z))continue;
            // The local reference already means its chunk intersects the structure.
            // Reading the referenced start can cross the current worldgen region
            // even for an adjacent chunk; decoration needs only this local mask.
            var ready=level.getChunk(nearby.x,nearby.z,net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_REFERENCES,false);
            if(ready==null)continue;
            for(var reference:ready.getAllReferences().entrySet()){
                var key=registry.getKey(reference.getKey());
                if(reference.getValue().isEmpty()||key==null||!key.getNamespace().equals("guaniao")||!key.getPath().startsWith("avian_"))continue;
                if(!(reference.getKey() instanceof GuardianVillageStructure))return true;
                for(long packed:reference.getValue()){
                    if(!checked.add(key+":"+packed))continue;var startPos=new net.minecraft.world.level.ChunkPos(packed);
                    if(!level.hasChunk(startPos.x,startPos.z))return true;
                    var source=level.getChunk(startPos.x,startPos.z,net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS,false);if(source==null)return true;
                    var start=source.getAllStarts().get(reference.getKey());if(start==null)continue;
                    for(var piece:start.getPieces()){
                        if(piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece road&&road.getElement().toString().contains("/road_")){
                            if(GuardianVillageLanes.nearRoad(level.getLevel().getServer().getStructureManager(),road,pos,clearance))return true;
                        }else{
                            var box=piece.getBoundingBox();if(pos.getX()>=box.minX()-clearance&&pos.getX()<=box.maxX()+clearance&&pos.getZ()>=box.minZ()-clearance&&pos.getZ()<=box.maxZ()+clearance)return true;
                        }
                    }
                }
            }
        }
        return false;
    }
    private static boolean replaceable(WorldGenLevel level,BlockPos pos){var state=level.getBlockState(pos);return state.isAir()||state.is(BlockTags.REPLACEABLE_BY_TREES)||state.is(BlockTags.LEAVES);}
    private static void put(WorldGenLevel level,BlockPos pos,BlockState state){if(level.ensureCanWrite(pos)&&replaceable(level,pos))level.setBlock(pos,state,2);}
    private static void crown(WorldGenLevel level,BlockPos center,int radius,int vertical,RandomSource random){
        var leaves=Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        double phase=Math.IEEEremainder(center.getX()*.173+center.getZ()*.219,Math.PI*2);
        for(int y=-vertical;y<=vertical;y++)for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++)
            if((double)(x*x+z*z)/(radius*radius)+(double)y*y/(vertical*vertical)<=1.12&&random.nextInt(20)!=0){
                double inner=(double)(x*x+z*z)/(radius*radius)+(double)y*y/(vertical*vertical);
                boolean hollow=inner<.48;
                boolean skylight=Math.abs(x-1.8*Math.sin(z/3.0+phase))<.9&&Math.abs(z-radius*.24*Math.cos(phase))<1.7;
                if(!hollow&&!skylight)put(level,center.offset(x,y,z),leaves);
            }
    }
}
