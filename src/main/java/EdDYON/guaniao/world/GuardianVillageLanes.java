package EdDYON.guaniao.world;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;

/** Sparse paths follow the ground without flattening their surrounding meadows. */
public final class GuardianVillageLanes {
    private GuardianVillageLanes(){}
    private record Details(List<BlockPos> paths,List<BlockPos> lamps,Set<Long> mask){}
    private static final Map<StructureTemplate,Details> CACHE=Collections.synchronizedMap(new WeakHashMap<>());
    private static Details details(StructureTemplateManager manager,PoolElementStructurePiece piece){
        String name=piece.getElement().toString();
        for(int i=0;i<4;i++){
            String id="guardian/vanilla/road_"+i;if(!name.contains("guaniao:"+id+"]"))continue;
            var template=manager.getOrCreate(new ResourceLocation("guaniao",id));
            return CACHE.computeIfAbsent(template,key->{
                var paths=new ArrayList<BlockPos>();var settings=new StructurePlaceSettings();
                for(var block:List.of(Blocks.DIRT_PATH,Blocks.COARSE_DIRT,Blocks.GRAVEL,Blocks.JIGSAW))
                    key.filterBlocks(BlockPos.ZERO,settings,block).stream().map(info->info.pos().immutable()).forEach(paths::add);
                var lamps=key.filterBlocks(BlockPos.ZERO,settings,Blocks.LANTERN).stream().map(info->info.pos().immutable()).toList();
                var mask=new HashSet<Long>();for(var pos:paths)mask.add(BlockPos.asLong(pos.getX(),0,pos.getZ()));
                return new Details(List.copyOf(paths),lamps,Set.copyOf(mask));
            });
        }
        return new Details(List.of(),List.of(),Set.of());
    }
    public static List<BlockPos> pathCells(StructureTemplateManager manager,PoolElementStructurePiece piece){
        return details(manager,piece).paths().stream().map(pos->world(piece,pos)).toList();
    }
    public static boolean nearRoad(StructureTemplateManager manager,PoolElementStructurePiece piece,BlockPos pos,int padding){
        var inverse=switch(piece.getRotation()){case CLOCKWISE_90->Rotation.COUNTERCLOCKWISE_90;case COUNTERCLOCKWISE_90->Rotation.CLOCKWISE_90;default->piece.getRotation();};
        var local=StructureTemplate.transform(pos.subtract(piece.getPosition()),Mirror.NONE,inverse,BlockPos.ZERO);var mask=details(manager,piece).mask();
        for(int x=-padding;x<=padding;x++)for(int z=-padding;z<=padding;z++)if(x*x+z*z<=padding*padding&&mask.contains(BlockPos.asLong(local.getX()+x,0,local.getZ()+z)))return true;
        return false;
    }
    private static BlockPos world(PoolElementStructurePiece piece,BlockPos local){return StructureTemplate.transform(local,Mirror.NONE,piece.getRotation(),BlockPos.ZERO).offset(piece.getPosition());}
    private static int ground(WorldGenLevel level,ChunkGenerator generator,int x,int z){return generator.getFirstOccupiedHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,level,level.getLevel().getChunkSource().randomState());}
    private static boolean inside(List<BoundingBox> houses,BlockPos pos){return houses.stream().anyMatch(b->pos.getX()>=b.minX()&&pos.getX()<=b.maxX()&&pos.getZ()>=b.minZ()&&pos.getZ()<=b.maxZ());}
    private static boolean soil(BlockState state){return state.is(Blocks.DIRT)||state.is(Blocks.GRASS_BLOCK)||state.is(Blocks.COARSE_DIRT)||state.is(Blocks.ROOTED_DIRT)||state.is(Blocks.STONE);}
    public static void grade(WorldGenLevel level,ChunkGenerator generator,BoundingBox chunkBox,PoolElementStructurePiece piece,List<BoundingBox> houses){
        var data=details(level.getLevel().getServer().getStructureManager(),piece);
        for(var local:data.paths()){
            var authored=world(piece,local);if(!chunkBox.isInside(authored)||inside(houses,authored))continue;
            int target=ground(level,generator,authored.getX(),authored.getZ());if(Math.abs(target-authored.getY())>14)continue;
            for(int y=Math.min(target,authored.getY())-2;y<=Math.max(target,authored.getY())+3;y++){
                var pos=new BlockPos(authored.getX(),y,authored.getZ());var old=level.getBlockState(pos);
                if(old.getBlock() instanceof BaseEntityBlock||old.getBlock() instanceof FenceBlock||old.is(Blocks.LANTERN))continue;
                if(y<=target)level.setBlock(pos,(y==target?Blocks.DIRT_PATH:Blocks.DIRT).defaultBlockState(),2);
                else if(old.isAir()||old.canBeReplaced()||soil(old)||old.is(Blocks.DIRT_PATH)||old.is(Blocks.GRAVEL))level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            }
        }
        for(var local:data.lamps()){
            var oldLamp=world(piece,local);if(!chunkBox.isInside(oldLamp)||inside(houses,oldLamp))continue;
            int target=ground(level,generator,oldLamp.getX(),oldLamp.getZ());var lamp=new BlockPos(oldLamp.getX(),target+2,oldLamp.getZ());
            if(lamp.equals(oldLamp))continue;
            if(level.getBlockState(oldLamp).is(Blocks.LANTERN))level.setBlock(oldLamp,Blocks.AIR.defaultBlockState(),2);
            if(level.getBlockState(oldLamp.below()).getBlock() instanceof FenceBlock)level.setBlock(oldLamp.below(),Blocks.AIR.defaultBlockState(),2);
            if(level.getBlockState(lamp).isAir()||level.getBlockState(lamp).canBeReplaced()){
                level.setBlock(lamp.below(),Blocks.SPRUCE_FENCE.defaultBlockState(),2);level.setBlock(lamp,Blocks.LANTERN.defaultBlockState(),2);
            }
        }
    }
    public static void seatPlot(WorldGenLevel level,ChunkGenerator generator,BoundingBox chunkBox,PoolElementStructurePiece plot){
        var box=plot.getBoundingBox();int floor=plot.getPosition().getY()+1;
        for(int x=Math.max(box.minX(),chunkBox.minX());x<=Math.min(box.maxX(),chunkBox.maxX());x++)for(int z=Math.max(box.minZ(),chunkBox.minZ());z<=Math.min(box.maxZ(),chunkBox.maxZ());z++){
            int natural=ground(level,generator,x,z);if(Math.abs(natural-floor)>14)continue;
            boolean edge=x==box.minX()||x==box.maxX()||z==box.minZ()||z==box.maxZ();
            for(int y=natural+1;y<floor;y++){
                var pos=new BlockPos(x,y,z);if(level.getBlockState(pos).isAir()||soil(level.getBlockState(pos)))
                    level.setBlock(pos,(edge?Blocks.MOSSY_COBBLESTONE:Blocks.DIRT).defaultBlockState(),2);
            }
            for(int y=floor+1;y<=Math.max(floor+3,natural+1);y++){
                var pos=new BlockPos(x,y,z);if(soil(level.getBlockState(pos)))level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            }
        }
    }
}
