package EdDYON.guaniao.world;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;

/** Small timber entrances frame the long approach paths without narrowing their walking lanes. */
final class GuardianVillageWayfinding {
    private GuardianVillageWayfinding(){}
    static void place(WorldGenLevel level,BoundingBox chunkBox,PiecesContainer pieces,RandomSource random){
        var houses=pieces.pieces().stream().filter(p->p instanceof PoolElementStructurePiece q
                &&!q.getElement().toString().contains("/center]")&&!q.getElement().toString().contains("/road_")).map(StructurePiece::getBoundingBox).toList();
        for(var piece:pieces.pieces())if(piece instanceof PoolElementStructurePiece road&&road.getElement().toString().contains("/road_")){
            var box=road.getBoundingBox();if(Math.max(box.getXSpan(),box.getZSpan())<60)continue;
            for(var entry:road.getElement().getShuffledJigsawBlocks(level.getLevel().getServer().getStructureManager(),road.getPosition(),road.getRotation(),random)){
                if(!entry.nbt().getString("name").equals("guaniao:road"))continue;
                var outward=JigsawBlock.getFrontFacing(entry.state()).getOpposite();var across=outward.getClockWise();
                var middle=entry.pos().relative(outward,61);
                // Use the same terrain sample as the road, so both halves agree even when
                // the arch crosses a chunk boundary and one chunk has not been placed yet.
                int floor=level.getLevel().getChunkSource().getGenerator().getFirstOccupiedHeight(middle.getX(),middle.getZ(),
                        net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,level,level.getLevel().getChunkSource().randomState());
                var base=new BlockPos(middle.getX(),floor,middle.getZ());
                if(overlaps(houses,base,across))continue;
                for(int side:new int[]{-2,2}){
                    var foot=base.relative(across,side);
                    for(int y=-2;y<=4;y++)put(level,chunkBox,foot.above(y),Blocks.SPRUCE_LOG.defaultBlockState());
                    put(level,chunkBox,foot.above(5),Blocks.LANTERN.defaultBlockState());
                }
                for(int side=-1;side<=1;side++)put(level,chunkBox,base.relative(across,side).above(4),Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,across.getAxis()));
            }
        }
    }
    private static boolean overlaps(List<BoundingBox> houses,BlockPos base,Direction across){
        for(int side=-2;side<=2;side++){var p=base.relative(across,side);for(var box:houses)
            if(p.getX()>=box.minX()&&p.getX()<=box.maxX()&&p.getZ()>=box.minZ()&&p.getZ()<=box.maxZ())return true;}
        return false;
    }
    private static void put(WorldGenLevel level,BoundingBox chunkBox,BlockPos p,net.minecraft.world.level.block.state.BlockState state){
        if(chunkBox.isInside(p))level.setBlock(p,state,2);
    }
}
