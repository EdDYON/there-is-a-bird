package EdDYON.guaniao.world;

import EdDYON.guaniao.registry.GuaniaoStructureTypes;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.*;

/** One linked village, split into native region-sized starts around the same settlement site. */
public final class AvianVillagePlacement extends RandomSpreadStructurePlacement {
    public static final Codec<AvianVillagePlacement> CODEC=Codec.unit(AvianVillagePlacement::new);
    public static final int DISTRICT_OFFSET=7;
    public static java.util.List<ChunkPos> districts(ChunkPos center){return java.util.List.of(center,new ChunkPos(center.x+DISTRICT_OFFSET,center.z),new ChunkPos(center.x-DISTRICT_OFFSET,center.z),new ChunkPos(center.x,center.z+DISTRICT_OFFSET),new ChunkPos(center.x,center.z-DISTRICT_OFFSET));}
    public AvianVillagePlacement(){super(AvianBasinShape.CELL/16,0,RandomSpreadType.LINEAR,76230619);}
    @Override public ChunkPos getPotentialStructureChunk(long seed,int chunkX,int chunkZ){
        var basin=AvianBasinShape.layout(Math.floorDiv(chunkX,spacing()),Math.floorDiv(chunkZ,spacing()));
        var village=AvianBasinTerrain.village(seed,basin);return new ChunkPos(village.x()>>4,village.z()>>4);
    }
    @Override protected boolean isPlacementChunk(ChunkGeneratorStructureState state,int chunkX,int chunkZ){
        var basin=AvianBasinShape.basin(state.randomState().sampler(),Math.floorDiv(chunkX,spacing()),Math.floorDiv(chunkZ,spacing()));
        var context=AvianBasinTerrain.context(state.randomState());if(!basin.selected()||context==null||!context.hasVillage(basin))return false;
        var village=context.village(basin);int dx=chunkX-(village.x()>>4),dz=chunkZ-(village.z()>>4);
        return (dx==0||dz==0)&&(Math.abs(dx)+Math.abs(dz)==0||Math.abs(dx)+Math.abs(dz)==DISTRICT_OFFSET);
    }
    @Override public StructurePlacementType<?> type(){return GuaniaoStructureTypes.BASIN_VILLAGE.get();}
}
