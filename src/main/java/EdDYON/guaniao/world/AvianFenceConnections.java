package EdDYON.guaniao.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.LevelChunk;

/** Repair generated fence arms after adjacent chunks exist, without loading new chunks. */
public final class AvianFenceConnections {
    private AvianFenceConnections(){}
    public static void repairChunk(ServerLevel level,LevelChunk chunk){
        var sections=chunk.getSections();var base=chunk.getPos();
        for(int i=0;i<sections.length;i++){
            var section=sections[i];if(!section.maybeHas(state->state.getBlock() instanceof FenceBlock||state.getBlock() instanceof FenceGateBlock))continue;
            for(int x=0;x<16;x++)for(int y=0;y<16;y++)for(int z=0;z<16;z++){
                var state=section.getBlockState(x,y,z);if(!(state.getBlock() instanceof FenceBlock)&&!(state.getBlock() instanceof FenceGateBlock))continue;
                var pos=new BlockPos(base.getMinBlockX()+x,chunk.getMinBuildHeight()+i*16+y,base.getMinBlockZ()+z);repair(level,pos);
                if(x==0)repair(level,pos.west());if(x==15)repair(level,pos.east());if(z==0)repair(level,pos.north());if(z==15)repair(level,pos.south());
            }
        }
    }
    private static void repair(ServerLevel level,BlockPos pos){
        if(level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)return;
        var state=level.getBlockState(pos);if(!(state.getBlock() instanceof FenceBlock)&&!(state.getBlock() instanceof FenceGateBlock))return;
        for(var direction:Direction.Plane.HORIZONTAL){var p=pos.relative(direction);if(level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)==null)return;}
        var connected=Block.updateFromNeighbourShapes(state,level,pos);
        if(connected!=state)level.setBlock(pos,connected,Block.UPDATE_CLIENTS);
    }
}
